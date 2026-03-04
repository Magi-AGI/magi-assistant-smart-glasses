const { WebSocketServer } = require("ws");

const PORT = parseInt(process.env.PORT || "9090", 10);
const wss = new WebSocketServer({ port: PORT });

console.log(`Echo server listening on ws://0.0.0.0:${PORT}`);

wss.on("connection", (ws, req) => {
  const addr = req.socket.remoteAddress;
  console.log(`[+] Client connected from ${addr}`);

  ws.on("message", (data) => {
    const msg = data.toString();
    // Echo ping as pong with original timestamp
    if (msg.startsWith("ping:")) {
      const ts = msg.slice(5);
      ws.send(`pong:${ts}`);
    } else {
      ws.send(msg);
    }
  });

  ws.on("close", (code, reason) => {
    console.log(`[-] Client disconnected: ${code} ${reason}`);
  });

  ws.on("error", (err) => {
    console.error(`[!] Error: ${err.message}`);
  });
});
