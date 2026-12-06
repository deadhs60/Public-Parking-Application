package com.parkingapp.net;

import com.parkingapp.model.ParkingLot;
import com.parkingapp.model.ParkingSlot;
import com.parkingapp.model.UserAccount;
import com.parkingapp.model.UserRole;
import com.parkingapp.model.VehicleType;
import com.parkingapp.service.NearestParkingFinder.LotRecommendation;
import com.parkingapp.service.ParkingService;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;

public class LanParkingServer {

    private final ParkingService parkingService;
    private final int port;
    private HttpServer server;

    public LanParkingServer(ParkingService parkingService, int port) {
        this.parkingService = parkingService;
        this.port = port;
    }

    public void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("0.0.0.0", port), 0);
        server.createContext("/", this::handleMobileApp);
        server.createContext("/api/login", this::handleLogin);
        server.createContext("/api/logout", this::handleLogout);
        server.createContext("/api/register", this::handleRegister);
        server.createContext("/api/lots", this::handleLots);
        server.createContext("/api/hold", this::handleHold);
        server.setExecutor(Executors.newCachedThreadPool());
        server.start();
    }

    public void stop() {
        if (server != null) server.stop(0);
    }

    private void handleMobileApp(HttpExchange exchange) throws IOException {
        String html = """
                <!DOCTYPE html>
                <html>
                <head>
                  <meta name="viewport" content="width=device-width, initial-scale=1.0">
                  <meta http-equiv="Cache-Control" content="no-store, no-cache, must-revalidate" />
                  <meta http-equiv="Pragma" content="no-cache" />
                  <meta http-equiv="Expires" content="0" />
                  <title>Smart Public Parking</title>
                  <style>
                    body { font-family: Arial, sans-serif; margin: 14px; background: #f1f5f9; color: #0f172a; }
                    .box { background: #fff; padding: 14px; border-radius: 10px; box-shadow: 0 2px 6px rgba(0,0,0,0.08); margin-bottom: 12px; }
                    input, select, button { width: 100%; padding: 9px; margin: 6px 0; border-radius: 6px; border: 1px solid #cbd5e1; box-sizing: border-box; }
                    button { background: #2563eb; color: #fff; border: none; font-weight: bold; cursor: pointer; }
                    button.warn { background: #dc2626; }
                    button.gray { background: #475569; }
                    .top-row { display: flex; justify-content: space-between; align-items: center; gap: 8px; }
                    .top-row button { width: auto; padding: 7px 14px; margin: 0; }
                    .slot { display: inline-block; width: 46%; margin: 2%; padding: 8px; border-radius: 8px; border: 1px solid #94a3b8; box-sizing: border-box; vertical-align: top; }
                    .AVAILABLE { background: #dcfce7; }
                    .HELD { background: #fef9c3; }
                    .OCCUPIED { background: #fee2e2; }
                    .hidden { display: none; }
                  </style>
                </head>
                <body>
                  <div id="authBox" class="box">
                    <h3>Commuter Login / Register</h3>
                    <small>Demo: KA01AB1234 / pass123</small>
                    <input id="authName" placeholder="Full Name" />
                    <input id="authVeh" placeholder="Vehicle Number (e.g. KA01AB1234)" value="KA01AB1234" />
                    <input id="authPass" type="password" placeholder="Password" value="pass123" />
                    <button onclick="loginUser()">Login</button>
                    <button onclick="registerUser()" style="background:#0f766e;">Register New Vehicle</button>
                    <p id="authMsg" style="color:#dc2626;"></p>
                  </div>

                  <div id="dashBox" class="hidden">
                    <div class="box">
                      <div class="top-row">
                        <div id="userBanner" style="font-weight:bold;"></div>
                        <button class="gray" onclick="logoutUser()">Logout</button>
                      </div>
                      <label>Parking Lot:</label>
                      <select id="lotSelect" onchange="renderLot()"></select>
                      <label>Vehicle Type:</label>
                      <select id="vehTypeSelect" onchange="renderLot()">
                        <option value="CAR">CAR</option>
                        <option value="BIKE">BIKE</option>
                      </select>
                      <button id="nearestBtn" class="warn hidden" onclick="showNearest()">Find Nearest Available Parking</button>
                      <div id="nearestBox"></div>
                    </div>
                    <div id="slotsBox" class="box"></div>
                  </div>

                  <script>
                    let pollTimer = null;
                    let lotsCache = [];

                    function getToken() {
                      return sessionStorage.getItem('parkingToken');
                    }

                    function authHeaders() {
                      const t = getToken();
                      return t ? { 'X-Session-Token': t } : {};
                    }

                    function showLoginScreen(msg) {
                      if (pollTimer) {
                        clearInterval(pollTimer);
                        pollTimer = null;
                      }
                      sessionStorage.removeItem('parkingToken');
                      sessionStorage.removeItem('parkingUser');
                      document.getElementById('dashBox').classList.add('hidden');
                      document.getElementById('authBox').classList.remove('hidden');
                      if (msg) document.getElementById('authMsg').innerText = msg;
                    }

                    async function loginUser() {
                      const id = document.getElementById('authVeh').value;
                      const pass = document.getElementById('authPass').value;
                      const res = await fetch(`/api/login?id=${encodeURIComponent(id)}&password=${encodeURIComponent(pass)}`);
                      const data = await res.json();
                      if (!data.ok) {
                        document.getElementById('authMsg').innerText = data.message;
                        return;
                      }
                      sessionStorage.setItem('parkingToken', data.token);
                      sessionStorage.setItem('parkingUser', data.userId);
                      document.getElementById('authMsg').innerText = '';
                      document.getElementById('authBox').classList.add('hidden');
                      document.getElementById('dashBox').classList.remove('hidden');
                      document.getElementById('userBanner').innerText = 'Logged In: ' + data.userId;
                      await fetchLots();
                      if (!pollTimer) pollTimer = setInterval(fetchLots, 3000);
                    }

                    async function logoutUser() {
                      const t = getToken();
                      if (t) {
                        await fetch('/api/logout', { method: 'POST', headers: { 'X-Session-Token': t } }).catch(() => {});
                      }
                      showLoginScreen('Session closed. Please login again.');
                      history.replaceState(null, '', location.href);
                    }

                    async function registerUser() {
                      const name = document.getElementById('authName').value;
                      const id = document.getElementById('authVeh').value;
                      const pass = document.getElementById('authPass').value;
                      const res = await fetch(`/api/register?name=${encodeURIComponent(name)}&id=${encodeURIComponent(id)}&password=${encodeURIComponent(pass)}`, { method: 'POST' });
                      const data = await res.json();
                      document.getElementById('authMsg').innerText = data.message;
                    }

                    async function fetchLots() {
                      if (!getToken()) {
                        showLoginScreen('Session expired or logged out.');
                        return;
                      }
                      const res = await fetch('/api/lots', { headers: authHeaders() });
                      if (res.status === 401) {
                        showLoginScreen('Session invalid. Please login again.');
                        return;
                      }
                      const data = await res.json();
                      lotsCache = data.lots;
                      const sel = document.getElementById('lotSelect');
                      const prev = sel.value;
                      sel.innerHTML = '';
                      for (const l of lotsCache) {
                        const opt = document.createElement('option');
                        opt.value = l.id;
                        opt.text = `${l.name} (${l.category})`;
                        sel.appendChild(opt);
                      }
                      if (prev) sel.value = prev;
                      renderLot();
                    }

                    function renderLot() {
                      const lotId = document.getElementById('lotSelect').value;
                      const vType = document.getElementById('vehTypeSelect').value;
                      const lot = lotsCache.find(x => x.id === lotId);
                      if (!lot) return;

                      const vacant = vType === 'CAR' ? lot.vacantCar : lot.vacantBike;
                      const nearBtn = document.getElementById('nearestBtn');
                      if (vacant === 0) {
                        nearBtn.classList.remove('hidden');
                      } else {
                        nearBtn.classList.add('hidden');
                        document.getElementById('nearestBox').innerHTML = '';
                      }

                      let h = `<h4>${lot.name} — Vacant ${vType}: ${vacant}</h4>`;
                      for (const s of lot.slots.filter(x => x.vehicleType === vType)) {
                        h += `<div class="slot ${s.status}">`;
                        h += `<b>${s.slotId}</b><br/>${s.status}`;
                        if (s.status === 'HELD' && s.heldAt) h += `<br/><small>Since ${s.heldAt}</small>`;
                        if (s.status === 'AVAILABLE') {
                          h += `<button onclick="hold('${lot.id}','${s.slotId}')">Hold Slot</button>`;
                        }
                        h += `</div>`;
                      }
                      document.getElementById('slotsBox').innerHTML = h;
                    }

                    function showNearest() {
                      const lotId = document.getElementById('lotSelect').value;
                      const vType = document.getElementById('vehTypeSelect').value;
                      const lot = lotsCache.find(x => x.id === lotId);
                      const list = vType === 'CAR' ? lot.nearestCar : lot.nearestBike;
                      if (!list || list.length === 0) {
                        document.getElementById('nearestBox').innerHTML = '<p>No vacant parking nearby.</p>';
                        return;
                      }
                      document.getElementById('nearestBox').innerHTML =
                        '<p><b>Nearest Available:</b><br/>' +
                        list.map(n => `• ${n.name} (${n.km} km) — <b>${n.vacant}</b> free`).join('<br/>') +
                        '</p>';
                    }

                    async function hold(lotId, slotId) {
                      if (!getToken()) {
                        showLoginScreen('Please login first.');
                        return;
                      }
                      const res = await fetch(`/api/hold?lotId=${encodeURIComponent(lotId)}&slotId=${encodeURIComponent(slotId)}`, {
                        method: 'POST',
                        headers: authHeaders()
                      });
                      if (res.status === 401) {
                        showLoginScreen('Session ended.');
                        return;
                      }
                      const data = await res.json();
                      alert(data.message);
                      fetchLots();
                    }

                    window.addEventListener('pageshow', function() {
                      if (!getToken()) {
                        showLoginScreen();
                      } else {
                        fetchLots();
                      }
                    });
                  </script>
                </body>
                </html>
                """;
        send(exchange, 200, "text/html; charset=UTF-8", html);
    }

    private UserAccount requireCommuter(HttpExchange ex) throws IOException {
        String token = ex.getRequestHeaders().getFirst("X-Session-Token");
        UserAccount acc = parkingService.getSessionAccount(token);
        if (acc == null || acc.getRole() != UserRole.COMMUTER) {
            send(ex, 401, "application/json", "{\"ok\":false,\"message\":\"Unauthorized\"}");
            return null;
        }
        return acc;
    }

    private void handleLogin(HttpExchange exchange) throws IOException {
        Map<String, String> q = parseQuery(exchange.getRequestURI().getRawQuery());
        var session = parkingService.createSession(q.get("id"), q.get("password"), UserRole.COMMUTER);
        if (session != null) {
            send(exchange, 200, "application/json",
                    "{\"ok\":true,\"token\":\"" + esc(session.token) + "\",\"userId\":\"" + esc(session.account.getId()) + "\"}");
        } else {
            send(exchange, 401, "application/json", "{\"ok\":false,\"message\":\"Incorrect vehicle number or password.\"}");
        }
    }

    private void handleLogout(HttpExchange exchange) throws IOException {
        String token = exchange.getRequestHeaders().getFirst("X-Session-Token");
        parkingService.destroySession(token);
        send(exchange, 200, "application/json", "{\"ok\":true,\"message\":\"Logged out\"}");
    }

    private void handleRegister(HttpExchange exchange) throws IOException {
        Map<String, String> q = parseQuery(exchange.getRequestURI().getRawQuery());
        String err = parkingService.registerCommuter(q.get("id"), q.get("password"), q.get("name"));
        if (err == null) {
            send(exchange, 200, "application/json", "{\"ok\":true,\"message\":\"Registered! Tap Login to continue.\"}");
        } else {
            send(exchange, 400, "application/json", "{\"ok\":false,\"message\":\"" + esc(err) + "\"}");
        }
    }

    private void handleLots(HttpExchange exchange) throws IOException {
        if (requireCommuter(exchange) == null) return;
        StringBuilder sb = new StringBuilder("{\"lots\":[");
        List<ParkingLot> lots = parkingService.getLots();
        for (int i = 0; i < lots.size(); i++) {
            ParkingLot lot = lots.get(i);
            if (i > 0) sb.append(",");
            sb.append("{")
                    .append("\"id\":\"").append(esc(lot.getId())).append("\",")
                    .append("\"name\":\"").append(esc(lot.getName())).append("\",")
                    .append("\"category\":\"").append(esc(lot.getCategory())).append("\",")
                    .append("\"vacantCar\":").append(lot.getAvailableCount(VehicleType.CAR)).append(",")
                    .append("\"vacantBike\":").append(lot.getAvailableCount(VehicleType.BIKE)).append(",")
                    .append("\"nearestCar\":").append(toNearJson(parkingService.getNearestAlternatives(lot, VehicleType.CAR))).append(",")
                    .append("\"nearestBike\":").append(toNearJson(parkingService.getNearestAlternatives(lot, VehicleType.BIKE))).append(",")
                    .append("\"slots\":").append(toSlotsJson(lot.getSlots()))
                    .append("}");
        }
        sb.append("]}");
        send(exchange, 200, "application/json; charset=UTF-8", sb.toString());
    }

    private String toNearJson(List<LotRecommendation> list) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < Math.min(3, list.size()); i++) {
            LotRecommendation r = list.get(i);
            if (i > 0) sb.append(",");
            sb.append("{\"name\":\"").append(esc(r.lot.getName()))
                    .append("\",\"km\":\"").append(String.format("%.2f", r.distanceKm))
                    .append("\",\"vacant\":").append(r.availableSlots).append("}");
        }
        return sb.append("]").toString();
    }

    private String toSlotsJson(List<ParkingSlot> slots) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < slots.size(); i++) {
            ParkingSlot s = slots.get(i);
            if (i > 0) sb.append(",");
            String heldTime = s.getHeldAt() != null ? ParkingService.TIME_FMT.format(s.getHeldAt()) : null;
            sb.append("{\"slotId\":\"").append(esc(s.getSlotId()))
                    .append("\",\"vehicleType\":\"").append(s.getVehicleType())
                    .append("\",\"status\":\"").append(s.getStatus())
                    .append("\",\"heldAt\":").append(heldTime == null ? "null" : "\"" + esc(heldTime) + "\"")
                    .append("}");
        }
        return sb.append("]").toString();
    }

    private void handleHold(HttpExchange exchange) throws IOException {
        UserAccount acc = requireCommuter(exchange);
        if (acc == null) return;

        Map<String, String> q = parseQuery(exchange.getRequestURI().getRawQuery());
        ParkingLot lot = parkingService.getLots().stream()
                .filter(l -> l.getId().equals(q.get("lotId"))).findFirst().orElse(null);
        if (lot == null || q.get("slotId") == null) {
            send(exchange, 400, "application/json", "{\"ok\":false,\"message\":\"Invalid lot/slot\"}");
            return;
        }
        String res = parkingService.holdSlot(lot, q.get("slotId"), acc.getId());
        send(exchange, res.startsWith("OK:") ? 200 : 409, "application/json",
                "{\"ok\":" + res.startsWith("OK:") + ",\"message\":\"" + esc(res) + "\"}");
    }

    private Map<String, String> parseQuery(String raw) {
        Map<String, String> map = new HashMap<>();
        if (raw == null || raw.isEmpty()) return map;
        for (String pair : raw.split("&")) {
            String[] kv = pair.split("=", 2);
            map.put(URLDecoder.decode(kv[0], StandardCharsets.UTF_8),
                    kv.length > 1 ? URLDecoder.decode(kv[1], StandardCharsets.UTF_8) : "");
        }
        return map;
    }

    private String esc(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private void send(HttpExchange ex, int code, String ct, String body) throws IOException {
        byte[] b = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", ct);
        ex.getResponseHeaders().set("Cache-Control", "no-store, no-cache, must-revalidate");
        ex.sendResponseHeaders(code, b.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(b);
        }
    }
}