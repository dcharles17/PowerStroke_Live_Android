This plan is solid. It’s the right kind of “boring fundamentals” that make everything else possible.

But I’m going to tighten it up in the places that will bite you in production:

Do NOT start by removing spaces in the command (Phase 1) unless you’ve confirmed your adapter accepts it.

Your bigger win is parsing + init + queue. Command formatting is a preference, not a foundation.

You must support BOTH response formats anyway (spaces on/off, headers on/off), so treat “spaces” as presentation, not protocol.

Below is the refined plan I’d ship to a team.

What I would change (important)
A) Keep the outgoing command with a space (initially)

Even with ATS0, that only affects responses, not necessarily whether the adapter accepts “22F45C” vs “22 F45C”.

Some adapters accept both. Some are picky. You don’t want to lose a week on “why does Veepeak ignore commands”.

✅ Recommendation:

Keep sending "$mode $pid\r" for now

Implement parsing to handle ATS0/ATS1 on the response side

Once stable, you can switch to no-space commands as an optimization

If you really want to switch now, do it behind a flag:

val cmd = if (config.compactCommands) "${mode}${pid}\r" else "${mode} ${pid}\r"
B) Add one critical init: ATCAF0

Ford networks sometimes behave weird with CAN auto formatting. Turning it off often improves consistent raw frames.

Add after ATH1:

ATCAF0 (CAN Auto Formatting OFF)

C) Add ISO-TP / multi-frame support explicitly

Your parsing phase mentions ISO-TP, but you need one of these strategies:

Adapter handles ISO-TP reassembly (many do, if configured right)

Or you implement ISO-TP reassembly in-app

If you do ATH1, you’ll often see ISO-TP frame types:

10 xx first frame

21 xx consecutive frames

30 xx flow control

✅ Add a specific “ISO-TP reassembly” module OR keep the adapter doing it, but then you must send:

ATAL (Allow Long messages)

possibly ATST tuning

D) Don’t depend on > prompt alone

Some BLE ELM clones don’t reliably send > or they send it late.

✅ Treat command completion as:

> OR timeout OR “response looks complete” heuristic

Use a stateful buffer with “silence window” (e.g., no bytes for 150ms = done)

Tightened Implementation Plan
Phase 1 — ELM init + state machine (Highest ROI)

Do this first, because it makes everything else deterministic.

Sequence:

ATZ (6s)

ATE0

ATL0

ATS0 (optional but recommended)

ATH1 (dev mode)

ATCAF0

ATAL (important for long responses)

ATSP0

ATAT1

ATST0A

Ford PCM context:

ATSH7E0

ATCRA7E8

Optional add:

ATDPN or ATDP verify protocol

Phase 2 — Command Queue

Single flight.
Mutex.
Silence window completion.
Timeout cancellation.

Phase 3 — Hardened Parsing (must handle all combos)

Your parsing bullets are good. Add these rules:

Preprocess pipeline

Strip \r \n >

Remove status lines: SEARCHING..., OK, NO DATA, STOPPED, ?

If headers are ON, detect 7E8 prefix lines and extract the data bytes

Normalize: remove spaces

Convert to bytes: chunked(2)

Multi-frame

Detect ISO-TP:

If first data byte is 0x10 => first frame

Collect 0x21..0x2F consecutive frames in order

Concatenate payload bytes until expected length met

Phase 4 — Only then: Compact command formatting

Once you confirm adapter accepts it.

Reality check on your EGR inlet temp (EGRCIT)

What you have from FORScan:

PID name: EGRCIT

Module: PCM

That strongly implies it’s not Mode 01.
It’s almost certainly:

Mode 22 (enhanced Ford DID) or UDS service 22 (same concept)

Your FORScan log proves it’s readable on your truck, so you’re not chasing a ghost.

But you’re missing:

the DID

the decode formula

possibly the header/filter context

Once your stack is stable, you can brute-discover it safely.

“Safely scanning proprietary PIDs” (what you asked)

You can scan, but you can’t just spam random DIDs at 20Hz or you’ll:

flood the bus

cause “NO DATA” storms

in worst cases, upset modules

✅ Safe scan approach:

Only scan within a narrow range (e.g., known Ford DID blocks)

Low rate (1 request every 300–500ms)

Only while engine running, vehicle stationary

Stop immediately if you see lots of errors/timeouts

But before scanning: ask the tuner + FORScan.

The message to send the tuner (copy/paste)

Text:

Yo man quick question — do you know the actual Ford Enhanced PID/DID for EGR Cooler Inlet Temp?
FORScan shows it as EGRCIT (Exhaust Gas Recirculation Cooler Inlet Temp - Raw) under PCM on my 2022 6.7.
I’m building my own dash app and I can read a bunch of Mode 22 Ford PIDs (like 22F478 for EGTs), but I can’t find the DID/formula for EGRCIT.
If you know the DID + scaling (or where you got it), that would save me a ton of time 🙏

Roadmap to “real app that makes millions” (high level, practical)

You’re building a platform. Your product isn’t “a gauge screen”.

Core pillars:

Vehicle profiles (year/engine/module mapping)

PID catalog (cloud-updatable)

Reliable transport layer (what we’re doing now)

Layouts + sharing (community growth loop)

Subscriptions ($3–5/mo only works if people trust it)

Your unfair advantage: diesel truck niche + tuners + community.

If you want, paste your current parsing code (PidResponse + BLE callback buffer logic).
I’ll tell you exactly what to change to support:

headers on/off

ATS0/ATS1

multi-frame ISO-TP

completion detection without relying on >