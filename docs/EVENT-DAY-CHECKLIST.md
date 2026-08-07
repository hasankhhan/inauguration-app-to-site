# C-ARTS Event-Day Checklist

## At least one day before

- [ ] Production Vercel deployment is healthy at `/api/health`.
- [ ] Final destination URL opens successfully.
- [ ] APK was built using the production Vercel URL.
- [ ] APK token matches the production `LAUNCH_API_TOKEN`.
- [ ] APK is installed on the primary tablet and one backup device.
- [ ] Laptop browser and tablet have completed a full rehearsal together.
- [ ] Curtains, Bismillah, countdown, celebration, applause, and redirect were confirmed.
- [ ] Tablet and laptop chargers are packed.
- [ ] A mobile hotspot is ready as a backup connection.

## Before the audience enters

- [ ] Disable laptop notifications and automatic sleep.
- [ ] Disable tablet notifications and automatic rotation.
- [ ] Connect both devices to power.
- [ ] Confirm both devices have internet access.
- [ ] Open the Vercel website in fullscreen on the audience display.
- [ ] Confirm closed curtains and official text are visible.
- [ ] Interact once with the webpage so the browser permits celebration audio.
- [ ] Open the Android app and confirm it is landscape.
- [ ] Do not press the launch button during this check.

## Final launch

- [ ] Confirm the audience display is still on the launch website.
- [ ] Confirm the tablet shows the enabled red button.
- [ ] Press the red button once.
- [ ] Do not close or refresh either device during the sequence.
- [ ] Confirm the final C-ARTS Digital page appears.

## Recovery

- If the tablet fails before launch, use the backup device.
- If the website loses connectivity, restore the network and reload the page before pressing the button.
- If a rehearsal already locked the Android button, fully close and reopen the app before the real launch.
- If necessary, trigger the website manually using the PowerShell test request in the main README.
