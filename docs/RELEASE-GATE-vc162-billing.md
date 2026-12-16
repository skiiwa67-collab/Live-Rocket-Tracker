# RELEASE GATE: vc162 billing

HARD GATE (Chris Olsen, Dec 16, 2026, 9:58 AM CT): LRT vc162, the gated-Pro version meant for the Play Store release, MUST have billing properly wired and working before any release or Play Store publish. No shipping vc162 without working billing. Context: vc161 (1.0.151, commit 62d8a90 on patch/vc161-stage-fuel) ships with Pro gates OFF (ProConfig.gatesEnabled() false, placeholder product id), so every user gets Pro. Agents never publish to Play; Chris alone publishes.
