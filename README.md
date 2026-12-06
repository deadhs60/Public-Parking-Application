# Public Parking Application

A Java Swing desktop and LAN-enabled parking management system designed for public locations such as **Metro stations, Malls, Cinemas, and Railway Stations**. Commuters can check live slot availability, find nearby parking when a lot is full, and place temporary holds from their phone on the same local network (LAN), while gate operators manage check-ins, check-outs, payments, occupancy graphs, and audit logs.

---

## Key Features

- **Role-Based Access (Commuter & Operator):**
  - **Commuter:** Register (with mandatory full name, vehicle number, and password) or log in to view live slot availability (`AVAILABLE`, `HELD`, `OCCUPIED`) for `CAR` and `BIKE` without exposing other users' vehicle details.
  - **Operator:** Manage held reservations and direct walk-in check-ins, process check-outs with payment mode selection (`UPI`, `FASTAG`, `CARD_POS`, `CASH`), view live occupancy bars and total revenue, and inspect the check-in/check-out audit log.
- **Race-Condition & Hold Handling:** Uses `ReentrantLock` and scheduled hold expiration so simultaneous hold requests do not double-book the same slot, and unconfirmed holds automatically release after timeout.
- **Nearest Available Parking Finder:** Uses Haversine distance calculation to list nearby lots with vacant slots when the selected lot is full.
- **Same-LAN Mobile Access:** Embedded `HttpServer` (default port `8080`) serves a mobile-friendly commuter interface over the local network with session token handling and logout session invalidation.

---

## Demo Credentials

- **Commuters (Vehicle No. / Password):**
  - `KA01AB1234` / `pass123`
  - `KA05MN7890` / `pass123`
  - `MH12PQ4321` / `pass123`
- **Operators (Operator ID / Password):**
  - `OP01` / `admin123`
  - `OP02` / `admin123`

---

## How to Run in NetBeans?

- 1. Open the PublicParkingApp project in NetBeans.
2. Right-click the project -> Properties -> Run -> set Main Class to com.parkingapp.Main -> click OK.
3. Click Run (F6) to start the Swing UI and embedded LAN server on port 8080.

---

## Accessing from Mobile on the Same LAN

- 1. Connect both the laptop and mobile device to the same Wi-Fi or hotspot network.
2. Check the laptop's local IPv4 address (ipconfig on Windows or ip a on Linux).
3. Allow Java (java.exe) / port 8080 on private networks in the firewall if prompted.
4. Open http://<LAPTOP_IP>:8080 in the mobile browser, log in with a commuter vehicle number and password, select a parking lot, and hold an available slot.

---

## Project Structure (NetBeans Ant)

```text
PublicParkingApp/
├── README.md
├── build.xml
├── manifest.mf
├── nbproject/
└── src/
    └── com/
        └── parkingapp/
            ├── Main.java
            ├── model/
            ├── service/
            ├── ui/
            └── net/


