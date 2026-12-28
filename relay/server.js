'use strict';

const { WebSocketServer, WebSocket } = require('ws');
const { randomUUID, timingSafeEqual } = require('node:crypto');

const PORT = Number(process.env.PORT || 8787);
const ADMIN_TOKEN = process.env.ADMIN_TOKEN || '';
if (ADMIN_TOKEN.length < 24) {
  console.error('Bitte ADMIN_TOKEN als Umgebungsvariable setzen (mindestens 24 Zeichen).');
  process.exit(1);
}

const clients = new Map();
const admins = new Set();
const wss = new WebSocketServer({ host: '0.0.0.0', port: PORT });

function sendJson(socket, payload) {
  if (socket.readyState === WebSocket.OPEN) socket.send(JSON.stringify(payload));
}

function tokenMatches(candidate) {
  const a = Buffer.from(String(candidate || ''), 'utf8');
  const b = Buffer.from(ADMIN_TOKEN, 'utf8');
  return a.length === b.length && timingSafeEqual(a, b);
}

function broadcastClients() {
  const payload = {
    type: 'clients',
    clients: [...clients.entries()].map(([id, value]) => ({
      id,
      name: value.name,
      connectedAt: value.connectedAt
    }))
  };
  for (const admin of admins) sendJson(admin, payload);
}

wss.on('connection', (socket, request) => {
  const requestUrl = new URL(request.url || '/', `http://${request.headers.host || 'localhost'}`);
  const route = requestUrl.pathname;

  if (route === '/client') {
    const id = randomUUID();
    socket.role = 'client';
    socket.clientId = id;
    clients.set(id, { socket, name: 'Minecraft-Spieler', connectedAt: new Date().toISOString() });
    sendJson(socket, { type: 'connected' });
    broadcastClients();

    socket.on('message', raw => {
      let message;
      try { message = JSON.parse(raw.toString()); } catch { return; }
      if (message.type === 'hello') {
        const cleanName = String(message.name || 'Minecraft-Spieler').replace(/[^\p{L}\p{N}_ .-]/gu, '').slice(0, 32);
        const entry = clients.get(id);
        if (entry) entry.name = cleanName || 'Minecraft-Spieler';
        broadcastClients();
      }
    });

    socket.on('close', () => {
      clients.delete(id);
      broadcastClients();
    });
    return;
  }

  if (route === '/admin') {
    socket.role = 'admin-pending';
    const authTimer = setTimeout(() => socket.close(1008, 'Authentication required'), 7000);

    socket.on('message', raw => {
      let message;
      try { message = JSON.parse(raw.toString()); } catch { return; }

      if (socket.role === 'admin-pending') {
        if (message.type !== 'auth' || !tokenMatches(message.token)) {
          clearTimeout(authTimer);
          socket.close(1008, 'Invalid admin token');
          return;
        }
        clearTimeout(authTimer);
        socket.role = 'admin';
        admins.add(socket);
        broadcastClients();
        sendJson(socket, { type: 'status', connected: true });
        return;
      }

      if (socket.role !== 'admin' || message.type !== 'command') return;
      const allowedActions = new Set(['black_screen', 'clear_screen']);
      if (!allowedActions.has(message.action)) return;
      const target = clients.get(String(message.clientId || ''));
      if (!target) {
        sendJson(socket, { type: 'error', message: 'Spieler ist nicht mehr verbunden.' });
        return;
      }
      sendJson(target.socket, { type: 'action', action: message.action });
      sendJson(socket, { type: 'sent', clientId: message.clientId, action: message.action });
    });

    socket.on('close', () => {
      clearTimeout(authTimer);
      admins.delete(socket);
    });
    return;
  }

  socket.close(1008, 'Unknown endpoint');
});

wss.on('listening', () => {
  console.log(`PrankControl Relay läuft auf Port ${PORT}`);
  console.log('Endpunkte: /client und /admin');
  console.log('Für Verbindungen über das Internet bitte TLS/WSS per Reverse Proxy aktivieren.');
});

wss.on('error', error => console.error('[Relay]', error.message));
