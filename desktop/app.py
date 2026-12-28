import json
import queue
import threading
import tkinter as tk
from tkinter import ttk, messagebox

import websocket


class PrankControlApp:
    def __init__(self, root: tk.Tk):
        self.root = root
        self.root.title('PrankControl')
        self.root.geometry('760x520')
        self.root.minsize(650, 430)

        self.ws = None
        self.ws_lock = threading.Lock()
        self.events = queue.Queue()
        self.stop_event = threading.Event()
        self.clients = {}

        self.url_var = tk.StringVar(value='ws://127.0.0.1:8787/admin')
        self.token_var = tk.StringVar()
        self.status_var = tk.StringVar(value='Nicht verbunden')

        self._build_ui()
        self.root.after(150, self._poll_events)
        self.root.protocol('WM_DELETE_WINDOW', self._on_close)

    def _build_ui(self):
        outer = ttk.Frame(self.root, padding=14)
        outer.pack(fill='both', expand=True)

        ttk.Label(outer, text='PrankControl', font=('Segoe UI', 18, 'bold')).pack(anchor='w')
        ttk.Label(outer, text='Client-Mods, die die Fernsteuerung ausdrücklich aktiviert haben.').pack(anchor='w', pady=(0, 12))

        connection = ttk.LabelFrame(outer, text='Relay-Verbindung', padding=10)
        connection.pack(fill='x')
        ttk.Label(connection, text='WebSocket-Adresse').grid(row=0, column=0, sticky='w')
        ttk.Entry(connection, textvariable=self.url_var, width=58).grid(row=0, column=1, sticky='ew', padx=8)
        ttk.Label(connection, text='Admin-Token').grid(row=1, column=0, sticky='w', pady=(8, 0))
        ttk.Entry(connection, textvariable=self.token_var, show='•', width=58).grid(row=1, column=1, sticky='ew', padx=8, pady=(8, 0))
        self.connect_button = ttk.Button(connection, text='Verbinden', command=self.connect)
        self.connect_button.grid(row=0, column=2, rowspan=2, padx=(8, 0), sticky='ns')
        connection.columnconfigure(1, weight=1)

        ttk.Label(outer, textvariable=self.status_var).pack(anchor='w', pady=8)

        list_frame = ttk.LabelFrame(outer, text='Verbundene Spieler', padding=8)
        list_frame.pack(fill='both', expand=True)
        self.tree = ttk.Treeview(list_frame, columns=('name', 'status'), show='headings', selectmode='browse')
        self.tree.heading('name', text='Spieler')
        self.tree.heading('status', text='Status')
        self.tree.column('name', width=300)
        self.tree.column('status', width=120, anchor='center')
        self.tree.pack(fill='both', expand=True)

        actions = ttk.Frame(outer)
        actions.pack(fill='x', pady=(10, 0))
        ttk.Button(actions, text='Black Screen anzeigen', command=lambda: self.send_action('black_screen')).pack(side='left')
        ttk.Button(actions, text='Black Screen beenden', command=lambda: self.send_action('clear_screen')).pack(side='left', padx=8)
        ttk.Label(actions, text='Der Spieler kann den Bildschirm jederzeit mit ESC schließen.').pack(side='right')

    def connect(self):
        url = self.url_var.get().strip()
        token = self.token_var.get()
        if not (url.startswith('ws://') or url.startswith('wss://')) or not url.endswith('/admin'):
            messagebox.showerror('Adresse prüfen', 'Die Relay-Adresse muss mit ws:// oder wss:// beginnen und auf /admin enden.')
            return
        if len(token) < 24:
            messagebox.showerror('Token fehlt', 'Bitte den Admin-Token aus der Relay-Konfiguration eintragen.')
            return

        self.disconnect()
        self.stop_event.clear()
        self.status_var.set('Verbinde …')
        self.connect_button.configure(state='disabled')
        threading.Thread(target=self._connection_worker, args=(url, token), daemon=True).start()

    def _connection_worker(self, url: str, token: str):
        connection = None
        try:
            connection = websocket.WebSocket(enable_multithread=True)
            connection.connect(url, timeout=5)
            connection.send(json.dumps({'type': 'auth', 'token': token}))
            connection.settimeout(1)
            with self.ws_lock:
                self.ws = connection
            self.events.put(('status', 'Verbunden – warte auf Spieler'))

            while not self.stop_event.is_set():
                try:
                    raw = connection.recv()
                    if not raw:
                        break
                    self.events.put(('message', json.loads(raw)))
                except websocket.WebSocketTimeoutException:
                    continue
        except Exception as exc:
            self.events.put(('status', f'Verbindung fehlgeschlagen: {exc}'))
        finally:
            if connection is not None:
                try:
                    connection.close()
                except Exception:
                    pass
            with self.ws_lock:
                if self.ws is connection:
                    self.ws = None
            self.events.put(('disconnected', None))

    def disconnect(self):
        self.stop_event.set()
        with self.ws_lock:
            current = self.ws
            self.ws = None
        if current is not None:
            try:
                current.close()
            except Exception:
                pass
        self.connect_button.configure(state='normal')

    def send_action(self, action: str):
        selection = self.tree.selection()
        if not selection:
            messagebox.showinfo('Spieler auswählen', 'Wähle zuerst einen verbundenen Spieler aus.')
            return
        client_id = selection[0]
        client = self.clients.get(client_id)
        if not client:
            messagebox.showwarning('Nicht mehr verbunden', 'Dieser Spieler ist nicht mehr verbunden.')
            return
        label = 'schwarzen Bildschirm anzeigen' if action == 'black_screen' else 'schwarzen Bildschirm beenden'
        if not messagebox.askyesno('Aktion bestätigen', f'Bei {client["name"]} {label}?'):
            return
        payload = {'type': 'command', 'clientId': client_id, 'action': action}
        try:
            with self.ws_lock:
                if self.ws is None:
                    raise RuntimeError('Keine Relay-Verbindung')
                self.ws.send(json.dumps(payload))
        except Exception as exc:
            messagebox.showerror('Senden fehlgeschlagen', str(exc))

    def _poll_events(self):
        try:
            while True:
                kind, payload = self.events.get_nowait()
                if kind == 'status':
                    self.status_var.set(payload)
                elif kind == 'disconnected':
                    self.connect_button.configure(state='normal')
                elif kind == 'message':
                    self._handle_server_message(payload)
        except queue.Empty:
            pass
        self.root.after(150, self._poll_events)

    def _handle_server_message(self, message):
        if message.get('type') == 'clients':
            self.clients = {item['id']: item for item in message.get('clients', [])}
            selected = self.tree.selection()
            selected_id = selected[0] if selected else None
            for item in self.tree.get_children():
                self.tree.delete(item)
            for client_id, item in self.clients.items():
                self.tree.insert('', 'end', iid=client_id, values=(item.get('name', 'Spieler'), 'Online'))
            self.status_var.set(f'Verbunden – {len(self.clients)} Spieler online')
            if selected_id in self.clients:
                self.tree.selection_set(selected_id)
        elif message.get('type') == 'error':
            self.status_var.set(message.get('message', 'Relay-Fehler'))

    def _on_close(self):
        self.disconnect()
        self.root.destroy()


def main():
    root = tk.Tk()
    try:
        ttk.Style().theme_use('vista')
    except tk.TclError:
        pass
    PrankControlApp(root)
    root.mainloop()


if __name__ == '__main__':
    main()
