# EVACUAID Research Implementation TODO List

## 🗺️ Map & Location (Stability)
- [x] Optimize Map Engine Infrastructure (MainActivity startup)
- [x] Implement Software Rendering Fix for VSync issues
- [/] Finalize background location tracking reliability across test phone models
- [x] Fix "Null Island" (Ghana) initial marker position

## 🆘 SOS Module (Task 1)
- [ ] Implement One-Tap SOS trigger in the UI
- [ ] Create "SOS Sent" confirmation banner (Operational End Marker)
- [ ] Implement client-side signal execution logic (Server/Network trigger)

## 📊 Research Instrumentation (Latency Tracking)
- [ ] Insert millisecond-precision log timers for **Task 1: SOS Trigger Latency**
- [ ] Insert millisecond-precision log timers for **Task 2: Emergency Alert Fetch Time**
- [ ] Insert millisecond-precision log timers for **Task 3: Emergency Directory Load Time**
- [ ] Insert millisecond-precision log timers for **Task 4: Map & Route Render Time**

## 📢 Alerts & Services
- [ ] Build Real-Time Alert Feed UI on the Services screen
- [ ] Implement local caching for Alert data (Footnote [a] requirement)
- [ ] Integrate NCM (Notification Cloud Messaging) push notifications

## 🧪 Data Collection Preparation
- [ ] Create ADB batch script for Anti-Caching Protocol (`force-stop` + `trim-caches`)
- [ ] Setup testing environment for 30 trials (6 trials x 5 phones)

## 📝 Research Manuscript
- [ ] Update Chapter 2 (Literature Review on Caching & SOS Latency)
- [ ] Update Chapter 3 (Methodology, Statistical Treatment, & ADB Protocol)
