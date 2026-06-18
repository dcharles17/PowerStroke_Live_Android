Objective

Stabilize and standardize our BLE OBD communication layer so we can reliably:

Read Ford enhanced PCM DIDs (Mode 22 / UDS)

Support multi-frame ISO-TP responses

Properly address Ford PCM (7E0/7E8)

Prepare system for scalable DID discovery (EGRCIT and beyond)

Current implementation relies on adapter defaults. This is unsafe and inconsistent across devices.

Current Architecture

Transport: Native Android BluetoothGatt
Protocol Layer: ASCII ELM-style commands
BLE UUIDs:

Service: 0000fff0-0000-1000-8000-00805f9b34fb

Write: 0000fff2-0000-1000-8000-00805f9b34fb

Notify: 0000fff1-0000-1000-8000-00805f9b34fb

Commands are sent as ASCII + \r and parsed until > prompt.

Required Changes
1. Normalize Command Formatting

All commands must be sent as contiguous hex without spaces.

Correct
22F45C\r
22F468\r
221E1C\r
0105\r
Avoid
22 F45C\r
01 05\r
Implementation Rule

Before writing:

Remove all spaces from command

Append carriage return \r

Encode as ASCII

2. Mandatory ELM Initialization Sequence

Run this once immediately after BLE connection.

Each command must:

Wait for > prompt

Confirm OK or adapter response

Initialization Sequence
ATZ
ATE0
ATL0
ATS0
ATH1
ATSP0
ATAT1
ATST0A
Explanation
Command	Purpose
ATZ	Reset adapter
ATE0	Echo off (clean parsing)
ATL0	Linefeeds off
ATS0	Spaces off
ATH1	Headers on (debug mode)
ATSP0	Auto protocol
ATAT1	Adaptive timing
ATST0A	Set timeout
Timeout Recommendations

Initialization commands: 4–6 seconds max

Polling commands: 1–2 seconds

3. Set Ford PCM Context Before Mode 22 Reads

Ford PCM (2022 Super Duty):

TX (request): 7E0

RX (response): 7E8

Before sending any enhanced Mode 22 PID:

ATSH7E0
ATCRA7E8

Then send:

22F478
22F45C
22F468
221E1C

Without setting header, enhanced PIDs may silently fail.

4. Enable Multi-Frame Support (ISO-TP)

Some Ford DIDs return more than 7 bytes.

If responses appear truncated, add:

ATCFC1
ATCAF0
Command	Purpose
ATCFC1	Enable CAN flow control
ATCAF0	Disable auto-format

Only required if multi-frame responses are incomplete.

5. Harden Response Parsing

Continue waiting for > prompt, but parser must:

Accumulate all lines until >

Ignore:

SEARCHING...

OK

empty lines

Normalize:

trim whitespace

remove internal spaces

Handle multi-line ISO-TP responses

Example With Headers On
7E8 10 14 62 F4 78 ...
7E8 21 ...
>
Example Without Headers
62F478...
>

Parser must support both.

6. Protocol Forcing (If Auto Protocol Fails)

If ATSP0 is unstable, force CAN 11-bit 500k:

ATSP6

Then reapply:

ATSH7E0
ATCRA7E8
Transport Layer Requirements

We must move to a proper command queue system.

State Machine

CONNECTED

INIT_ELM

SET_MODULE_CONTEXT

POLL_LOOP

No command should send until prior command completes (> received).

Command Queue Rules

Single active command at a time

Track start time + timeout

Collect raw response

Parse only after prompt received

Cancel safely on timeout

Smoke Test Procedure

After implementing changes, run:

ATZ
ATE0
ATH1
ATSP0
ATSH7E0
ATCRA7E8
22F478

Expected result:

Response containing 62F478

Proper multi-frame assembly if applicable

If this works, BLE + UDS stack is confirmed functional.

Notes on Existing PID Usage

0105 (coolant) = valid Mode 01 PID

0187 = not standard OBD Mode 01; verify behavior

All Ford enhanced data (EGTs, EGRCIT, etc.) requires Mode 22 + correct header

Why This Matters

Without proper initialization and header control:

Enhanced PIDs fail silently

Multi-frame responses truncate

Adapter behavior varies by firmware

EGRCIT and other PCM DIDs cannot be reliably accessed

With these changes:

BLE behaves consistently like a real ELM client

Ford PCM DIDs become accessible

We unlock proper DID enumeration

System scales to other model years cleanly

Next Phase (Separate Document)

After transport stability:

Design safe DID enumeration engine

Build vehicle profile abstraction

Create internal DID catalog database

Begin structured EGRCIT discovery