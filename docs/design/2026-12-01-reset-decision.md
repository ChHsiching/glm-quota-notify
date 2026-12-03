# The best moment for a reset: scenarios and problems

Date: 2026-12-01, corrected 2026-12-02. Status: analysis for the implementation
and its tests. The prototype stands in for the algorithm with a simulation
(`simulateReset` in `prototype/src/app.js`) so that its screens have numbers;
that stand-in is not the algorithm and is not binding. Section 10 is the
reference model, run over every scenario, the formula and the properties; its
answers are the golden answers of the tests.

A reset here is the glossary's Reset, which the screens call 重置额度.

The owner's question, from which this starts: a Five-Hour Window is used up
(0 %), a reset is in hand, and the natural refresh is an hour away. Reset now,
or wait for the refresh, use that window, then reset, and have two windows?
Does resetting now lose anything?

## 1. The decision

**Inputs**, updated at every poll:

- The Five-Hour Window: the credits left `s` and the time to its natural
  refresh `τ`. Before the first request the window has not opened and `τ` does
  not exist.
- The Weekly Cycle: the credits left `q` and the time to its refresh `θ`.
- The resets in hand: the kind of each (Five-Hour or Weekly) and when each
  expires.
- The time: whether Peak Hours are on, and how far the next 14:00 or 18:00 is.
- The Burn Rate: credits an hour, which doubles in Peak Hours for the same
  tokens.

**Output**: a recommendation, not only a prediction.

- The action: which reset to use now, or to use at a stated moment, or to keep.
- A trigger for the automatic reset, such as "when the window after the next
  refresh reaches 1 %".
- Three figures: when credits can be used again, how long they last unbroken,
  and the tokens of a period.

**Objective**. The owner asked for the way that yields the most tokens.
Section 3 shows that the tokens of a long period hardly change; what changes
is the waiting and the waste. The objective is therefore ordered as follows
(confirmed by the owner on 2026-12-02, 都按推荐来):

1. The most tokens in a period: the next 24 hours for a Five-Hour reset, the
   rest of the Weekly Cycle for a Weekly one. Ways within two parts in a
   hundred of the best count as equal, since the pace is an estimate and a
   reset kept can still lift a real block.
2. Among equals: a reset kept, unless a way's first unbroken run is two hours
   longer; then the way that wastes no credit; then the one that waits less;
   then the reset spent later.
3. A way that makes a blocked owner wait must buy a first run longer than the
   best way that waits nothing (the rule of S8, 2026-12-02).

The automatic reset becomes an executor of this recommendation: the algorithm
outputs the trigger, the setting only runs it, under guards (fresh data, a gain
above zero, no reset in flight). Confirmed on 2026-12-02.

## 2. The rules to model

Verified (official FAQ and documents, quoted in
`docs/research/2026-11-25-glm-coding-plan-ui-facts.md`):

1. A Five-Hour Window opens at the first metered request and refreshes to full
   five hours later. After a refresh the next window opens at the next request,
   so a full window can wait without its clock running.
2. A reset refills its allowance at once **and restarts its cycle from the
   moment of use**: the next natural refresh is recalculated from that moment.
   This is what the owner's example turns on. After a reset the five-hour row
   may come back without a reset time until the next prompt (ZCode's code says
   so, the FAQ says the clock restarts at the moment of use, no capture decides
   it; `docs/research/2026-12-02-reset-facts.md`). The app follows the data: a
   window without a reset time is taken to open at its first request.
3. The Weekly Cycle runs seven days from the order and refreshes on that
   anchor, not on the calendar week. A Weekly reset moves the anchor to the
   moment of use.
4. A Weekly reset also refills the Five-Hour Window and does not use up a
   Five-Hour reset.
5. In Peak Hours (weekdays 14:00 to 18:00, UTC+8) credits are consumed at the
   standard rate; outside them at half. The rate follows the moment of each
   request, not the moment of a reset.
6. Every reset has its own validity period; using one cannot be undone.
7. Usage is taken from the window and from the cycle at once; what a window can
   use is the lesser of the two.

Section 8 lists what the sources settled and what waits for a Reset in hand.

## 3. Four conclusions

These shape the algorithm and belong in the tests as invariants.

1. **A reset is worth the credits it brings back.** On an empty window it is
   worth a full window. Used while `r` credits remain, it is worth `W − r` and
   the remainder is lost. While the Weekly Cycle is short, a Five-Hour reset is
   worth at most `q`.
2. **The tokens of a long period hardly change.** Whenever it is spent, a reset
   is worth a window. The differences come from four places only: a remainder
   thrown away, the price at the moment of consumption, a reset that expires
   unused, and a natural refresh replaced. The question is not whether
   something is lost but when the least is lost.
3. **The real cost of a reset is the clock it restarts.** Resetting now lets
   work start now and moves the next natural refresh five hours out.
4. **Waiting costs only while the owner is working.** For an owner blocked in
   the middle of a task every minute is lost; for one who has left, waiting is
   free and the reset should be kept.

## 4. The owner's example, and the rule it follows

Let `D` be the time a full window lasts at the current Burn Rate.

| Situation | Answer | Why |
|---|---|---|
| Window empty, refresh in `τ`, fast pace (`D + τ < 5 h`) | Wait for the refresh, reset when that window runs out | One wait of `τ` buys two windows joined. Resetting now means a wait of `5 h − D` after the first. Take the smaller |
| Window empty, slow pace (`D + τ ≥ 5 h`) | Reset now | The reset window lasts to its own refresh; waiting `τ` buys nothing |
| Window empty, `τ` long | Reset now | Otherwise hours of waiting |

So the owner's guess was half right: with a fast pace waiting wins, with a
slow pace resetting now wins. One more layer: **if the work in hand fits in one
window, resetting now buys only the wait `τ`**, and whether a reset is worth
that depends on how urgent the work is.

Without a boundary of price or cycle the rule is a formula, which serves as
the oracle for the tests: wait if and only if `τ < 5 h − D`. With boundaries,
only a simulation answers.

## 5. Every scenario

These situations are examples written on 2026-12-01, before the model existed,
to check it against; they are not rules, and the owner never stipulated them
(his example of 2026-12-02 was an example: “我只是举个例子”). The rule is the
computation of section 10. Where the model answers differently, the model is
right and the row says so.

| # | State | What is right |
|---|---|---|
| S1 | Window empty, `τ` short, fast pace, cycle ample | Wait for the refresh, reset when that window runs out |
| S2 | Window empty, slow pace | Reset now |
| S3 | Window empty, `τ` long | Reset now. The exception is Peak Hours ending while the block lasts to them: then wait for the half price and reset at 18:00, which buys more tokens and a longer first run (section 10, where S3 answers 18:00) |
| S4 | Credits left that will run out before the refresh | Never reset before they run out; then decide as in S1 to S3 |
| S5 | Credits last to the refresh | Leave the reset alone, unless it expires |
| S6 | The cycle has less than a window left | A Five-Hour reset is worth only `q`; near zero it is worth nothing, and the Weekly reset is the one to plan |
| S7 | The cycle is nearly used up, a Weekly reset in hand | Wait until `q` is near zero and the window is empty; if the cycle's refresh is hours away, wait for that |
| S8 | The cycle is used up, its refresh is far | Use the Weekly reset now, with the same look at the half price |
| S9 | A reset is about to expire | Use it before it expires whenever what it brings back exceeds what it throws away, working or not |
| S10 | Several Five-Hour resets, the owner working on | One after another as each window runs out, and stop when the time to the natural refresh is under `5 h − D` |
| S11 | Both kinds in hand, window empty, cycle ample | The Five-Hour reset first; the Weekly one is for the cycle running out |
| S12 | `τ` short and the half price near | Wait for the refresh: no reset spent, and half the price |
| S13 | The window has not opened | Nothing to reset; starting after 18:00 costs half |
| S14 | A reset or a refresh has just happened | Recommend no second reset until the data confirms it |
| S15 | Data stale or the API failing | No automatic recommendation; show the last data |

## 6. The problems, each with its resolution

1. **Demand is unknown.** The algorithm cannot know how much work lies ahead.
   Infer presence from the credits: falling credits mean the owner is working.
   Give a recommendation to reset only while the owner is working and blocked.
   Opening the confirmation is itself a sign of urgency, so the confirmation
   shows the figures of both ways.
2. **The Burn Rate is noisy.** Use the last 15 to 30 minutes of samples while
   the owner is working, otherwise the recent average at the same price, and
   say which one the figure rests on.
3. **The order of the objective.** Section 1: tokens of the period first, then
   the preferences among equals.
4. **Boundaries of price.** The price follows consumption. The algorithm answers
   two questions apart: when to reset, and when to work.
5. **A recommendation that flickers.** The figures change every minute; the
   recommendation must not follow. A tolerance and a delay: change only when
   another way is clearly better.
6. **How the automatic reset runs.** It executes the trigger of the
   recommendation under guards, instead of its own fixed condition.
7. **Several resets.** The one that expires first is spent first, and the
   whole chain is planned at once.
8. **Idempotency.** The API takes a `requestId`, but that it makes a request
   idempotent is not shown by any public source. A request whose outcome is
   unknown is therefore not sent again: the reset stays in flight and the
   state waits for the data (the reset's count falls, or the allowance rises)
   before any other request.
9. **Explanation.** Every recommendation carries a reason code and the three
   figures, and the assumptions stand next to the result.

## 7. The contract and the tests

What the algorithm returns:

```
Recommendation
  action      USE_NOW | USE_LATER | KEEP | NONE
  reset       kind (FIVE_HOUR | WEEK) and, with several, which one
  trigger     NOW | AT_EXHAUSTION | AFTER_REFRESH_THEN_EXHAUSTION | BEFORE_EXPIRY | AT_TIME
  figures     availableAt, unbrokenUntil, tokensOfThePeriod
  alternative the same figures for resetting now
  reason      a code from a fixed list
  basis       the Burn Rate and its source, the period, the assumptions
```

The tests:

- **Scenarios at a fixed clock**: S1 to S15, one case each, asserting the
  action, the trigger and the three figures.
- **The formula as an oracle**: without a boundary of price or cycle, the
  simulation must agree with `τ` against `5 h − D`.
- **Properties**:
  - Credits left and no reset expiring: never reset now.
  - A gain of zero: never a reset.
  - Stale data: never an automatic action.
  - A small change of the inputs: no change of the recommendation.
  - A reset in flight: never the same reset twice.
- **Replay**: recorded samples of real days, to check that the automatic reset
  spends no reset in vain.
- **Edges**: `τ` zero, `τ` absent, a Burn Rate of zero, exactly 14:00 and
  18:00, a weekend, the refresh of a cycle inside the plan.

## 8. What the sources settled, and what waits for a Reset in hand

Settled on 2026-12-02 (`docs/research/2026-12-02-reset-facts.md`: the desk
research of the morning and, read in full the same day, ZCode's open-source
client and its team's review record):

1. The "no reset needed" gate is in the clients. Both consoles refuse at a
   full allowance; ZCode's own client has no such gate, and no source holds
   the server's answer. The algorithm never asks for a reset whose gain is
   zero, so the answer is never needed.
2. The request names the reset that expires first. Without a name the first
   Reset is spent (one live report); the console marks the earliest 优先, and
   the platform redeems the earliest when it chooses (ZCode's record). The app
   names the earliest and no other.
3. A Weekly reset refills both allowances at once (one report with a capture).
   Whether it also restarts the clock of the Five-Hour Window is not shown; the
   model assumes it does.
4. A Five-Hour reset leaves the Weekly Cycle alone (the FAQ names "that
   allowance"). After it the five-hour row may come back without a reset time
   until the next prompt (rule 2). ZCode's client expects the same row and
   shows the moment of use plus five hours, or plus seven days, until the
   server gives a real window; the percentage is the server's.
5. Holidays: no official sentence names them. Peak Hours follow the literal
   weekday rule.
6. The outcome of a use is read from the data. ZCode's own record holds a use
   the backend had redeemed while its status was not confirmed 2.5 s later, and
   its client confirms a use only by a use time different from the one before
   the click. A request refused is a known outcome: both envelopes are
   recorded (HTTP 400 with code 400, or HTTP 200 with success false), and a use
   in the last moments of a validity is refused, not spent. The algorithm
   spends no later than fifteen minutes before a Reset expires. That the
   console's `requestId` makes a request idempotent is shown by no public
   source. The app sends one request at a time, reuses an id only after a
   definite failure, and after an unknown outcome sends nothing and waits for
   the data (problem 8).
7. A Reset in hand can leave without the app. ZCode's client names the
   platform's automatic and operational resets, and its own backend cannot
   tell a manual use from an automatic one. The app never infers a use from
   its own intention: a count that falls with no request in flight is a reset
   by another hand, and its remainder is wasted credits like any other.
8. The reset endpoints are rate limited (ZCode's record: bare 429s against a
   60 s poll). The app reads the list no faster than once a minute and never
   retries a 429 at once.
9. None of the five usage endpoints carries a server timestamp. The HTTP
   `Date` header is the only source of server time; the self-check page shows
   the offset it measures and flags it over ten seconds.

Waits for a Reset in hand (ticket #19; nothing depends on it): the quota
response and the reset list before a use the owner makes anyway, right after
it, and after the first request that follows, to confirm the rows of 3 and 4;
a credit delta across a weekday holiday (1 January 2027 is a Friday). Closed
by design and never measured: a use at 0 % used, the later-expiring record
named, two uses within a second, the replay of a `requestId`. None of these
can change the order of the ways; they confirm the inputs.

## 9. What the prototype shows of it

The monitor page names the way that comes first in a row under the tiles when a
decision is pending, and the confirmation of a reset carries the same result as
a note. Nothing else of the derivation is shown: the ways, their figures and
their curves are the algorithm's, not a page for the owner to study (the owner,
2026-12-01, on a page that compared them: “你这是往里塞了一大堆推演让用户学习吗”).
While the way that comes first uses the reset later and the automatic reset is
off, 开启自动重置 stands beside the reset buttons. The scenario `state=resetq` is
the owner's example. Settings › 重置额度 shows the algorithm on the current scene
(owner, 2026-12-01: “难道不是适配当前情况的吗”, then, on my deletion of his chart:
“什么鬼…我说了这里不应该是预览，而是展示我们的算法在当前场景的应用”). Not a
preview: no list of situations; the scene is the app's own, which the section
follows as the monitor page does. The card 额度规划 holds the allowances as they
are now in brief, the chart of the hours ahead under the two ways that come first
with the recommended one marked, and the sentence of the monitor page. When no
reset of the kind is in hand the card is absent; when the data cannot be trusted
(stale, confirming, a reset just spent) the reason is a notice. The stand-in
simulates over the next day at the current Burn Rate and ranks the ways as
section 1 orders them; it applies the rule of section 4 at every block, and so
agrees with the table of section 5 in every situation but S8. Its numbers
illustrate the screens and are not a result to test against.

What the stand-in showed of the order of the objective (each confirmed on 2026-12-02):

1. **S8** (the week used up at 16:20, a Weekly reset in hand). Tokens first says
   to wait until 17:42 for the half price of 18:00: 430 million against 412
   million tokens, for 85 minutes of waiting while blocked. Section 5 says now,
   and problem 4 keeps price apart from the moment of the reset. A wider
   tolerance is not the answer: at five parts in a hundred S2 keeps its reset,
   against section 5. What separates S8 from S1 is what the waiting buys: in
   S1 a first run six hours longer, in S8 tokens alone. Recommendation, to
   confirm: a way that makes a blocked owner wait must buy a longer first run,
   not tokens alone. Adopted as the first rule of the order in 10.8.
2. **S10 and S12**. At the pace of the sample a window at half price runs out
   ten minutes before its refresh. A reset spent there buys ten minutes. The
   ways that wait for a window to run out are candidates only where the rule of
   section 4 says a reset buys time; without that gate the two-hour exception of
   section 1 spends the reset ten minutes before a refresh, against section 5.
3. **S4, S7 and S9**. Two ways within the tolerance: the one with slightly fewer
   tokens is recommended because it wastes nothing. The screen states the wasted
   credits next to the way's name, or the recommendation reads as a fault.

## 10. The reference model and the golden answers

Written on 2026-12-02 before any implementation, at the owner's word that the
algorithm is designed first (“需不需要先设计好再开始”). It lives outside the
repository, in the prototype's harness (`plan-model.js` and `plan-check.js`
of `glm-quota-notify-prototype-tools`): pure functions over a fixed clock, run
against the fifteen scenarios, the formula of section 4 and the properties of
section 7. The implementation in Kotlin follows this section and is tested
against its answers; the stand-in of section 9 is not it. Two things the
stand-in could not do showed why: with a step of five minutes and a count of
tokens over a fixed 24 hours it missed the formula at the steady state (it
answered "keep" where the formula says wait, then reset), and it knew no way
at a change of price.

### 10.1 The scene

One account at one poll:

| Field | Meaning |
|---|---|
| `t` | the clock, server time |
| `w5`, `s5`, `r5` | the Five-Hour Window: its allowance, the credits left, the moment of its natural refresh; `r5` is absent before the first request, and after a reset until the next prompt |
| `wk`, `sw`, `rw` | the Weekly Cycle: the same three |
| `pace` | the Burn Rate: credits an hour at the standard rate. An hour of work costs `pace × price` credits; the price is 1 in Peak Hours and 0.5 otherwise |
| `working` | the owner is working: credits fell in the last 30 minutes, or the owner is at the page (the confirmation opened, the monitor page in front). An owner blocked for hours without a visit is not working |
| `fresh`, `confirming` | the data is not stale; no reset is in flight or of unknown outcome |
| `resets` | the resets in hand: a kind (`FIVE_HOUR` or `WEEK`), an expiry, a record |

### 10.2 Notices before any plan

Stale data: `NONE`, reason `DATA_STALE`. A reset in flight: `NONE`,
`OUTCOME_UNKNOWN`. A block whose end the data does not tell (the window empty
and no refresh time): `NONE`, `BLOCK_END_UNKNOWN`. A reset that has expired is
not in hand. In these states nothing is recommended and nothing is executed.

### 10.3 The kind to plan

The Weekly reset when the cycle cannot fill the window (`sw < w5 − s5`) and
one is in hand; otherwise the Five-Hour reset; otherwise the Weekly one. The
other kind's plan is computed and kept for its turn (S11).

### 10.4 An owner not working

The ways are no reset and before expiry. The answer is `KEEP`, `NOT_WORKING`,
or `USE_LATER BEFORE_EXPIRY` when the reset is about to expire and gives
something back (S9 as corrected).

### 10.5 The ways of a kind

1. No reset.
2. A first spend at each block ahead (at most twelve), then every later block
   that passes the gate; with one, two or three resets.
3. A spend at the next change of price while blocked, when the block lasts to
   it and it is within the length of Peak Hours (four hours at most).
4. A spend fifteen minutes before the earliest reset expires, when it expires
   within the period.
5. A spend now while credits remain, only when that reset would expire by the
   time the credits run out.

A block is a moment at which neither allowance lets work continue. The gate
at every spend made at a block, a spend at a change of price included: a gain
above zero; a wait `τ` of 30 minutes or more (the wait removed; the lead of
the pace alert); for a Five-Hour reset also `τ ≥ 5 h − life`, where life is
the time the refilled window lasts at the pace and the prices ahead, five
hours at most. The wait removed must be worth the wait caused. The spend
names the reset that expires first. Only the spends of an expiring reset
(below) pass without the gate.

### 10.6 The walk of a way

Exact, from event to event: a refresh, a change of price, the moment an
allowance runs out, the moment the way spends. The owner works at
`pace × price` whenever credits remain and waits otherwise. A Five-Hour reset
refills the window to the lesser of its allowance and the cycle's and restarts
the window's clock; a Weekly reset refills both and restarts the cycle. The
walk covers 24 hours plus one period of five hours for a Five-Hour reset, the
rest of the cycle for a Weekly one.

### 10.7 The figures of a way

- **Tokens of the period**, for the screen and for the ranking alike: the
  cumulative count at the period's end (24 hours, or the rest of the cycle),
  averaged over where that end falls in the cadence: the mean of the count
  at 24 h + φ for φ of -2.5 h to +2.5 h by 30 minutes. Why: the count over a
  fixed 24 hours moves with where the period ends in the cadence of five
  hours, by up to one window's use, so two ways that differed only in phase
  counted differently and the model answered "keep" at a steady block where
  the formula says wait. Averaged over one period centred on the end, the
  phase cancels and a continuous worker's count stays what the plain 24
  hours gives.
- **Waste.** The credits a spend overwrites.
- **Earliness.** Each credit weighed by how soon it was used: the area under
  the cumulative use. It replaces "less waiting", which says nothing when the
  cycle runs out inside the period and every way then idles alike.
- **The wait at the first block and the first run there.** The first block is
  the moment the credits would run out without a reset. A way that waits
  there is judged by the run the wait buys; a way that works or spends there,
  by the run it is in. A spend at the block continues the run, it does not
  end it. This is what makes S4 answer "when they run out" five minutes
  before they run out as well as five minutes after.

### 10.8 The order

1. Put last: a way that waits at the first block without a first run fifteen
   minutes longer than the best way that does not wait there (the rule of
   S8).
2. Tokens, phase-averaged; within two parts in a hundred equal.
3. A reset kept, unless a way of the same tier has more tokens than keeping
   or a first run two hours longer.
4. No waste.
5. The work done sooner (earliness).
6. The reset spent later.
7. The longer first run; then the way available sooner.

The recommendation shown before stays while its way (the same kind, the same
moment of spend within five minutes, the same count) stays in the top tier
and is not put last. It changes when its way is gone, out of the top tier, or
put last, and at no other time.

### 10.9 The answer

| Field | Content |
|---|---|
| `action` | `USE_NOW`, `USE_LATER`, `KEEP`, `NONE` |
| `trigger` | `NOW` (a spend at the block the owner is in), `AT_EXHAUSTION` (at the next block, no refresh before it), `AFTER_REFRESH_THEN_EXHAUSTION`, `AT_TIME` (a change of price), `BEFORE_EXPIRY` |
| `at` | the moment of the spend, when there is one |
| `availableAt` | when the owner works again |
| `unbrokenUntil` | the end of the first run at the first block |
| `tokens` | the tokens of the period |
| `idle`, `lost`, `spent` | the hours waited in the period, the credits wasted, the resets spent |
| `alternative` | the same figures for a spend now, forced past the gate |
| `reason` | `BLOCKED`, `AT_EXHAUSTION`, `REFRESH_SOON`, `WAIT_SHORT`, `PRICE_AHEAD`, `EXPIRING`, `NOTHING_TO_GAIN`, `NOT_WORKING`, `WEEK_LIMITED`, `BUYS_NOTHING`, `NO_RESET`, `DATA_STALE`, `OUTCOME_UNKNOWN`, `BLOCK_END_UNKNOWN` |

### 10.10 The golden answers

Pro plan (12,000 and 60,000 credits), Thursday 2026-11-26 at 16:20:07, the
cycle refreshing on 2026-11-30 at 21:35, the pace by the last 30 minutes
(the samples of section 5). Tokens are 4,000 to a credit.

| # | Scene | Answer | At | Works again | Unbroken until | Tokens of 24 h | If kept | Waste | Spent | Reason |
|---|---|---|---|---|---|---|---|---|---|---|


What differs from section 5, and why:

- **S3 answers 18:00, not now.** Blocked at 16:20 with the refresh four hours
  out, the model compares a spend now with a wait of 1 h 40 min for the half
  price. Waiting buys 4.5 % more tokens (the cycle is spent mostly at half
  price) and a first run of 4 h 48 min against 3 h 08 min, for the same
  waiting in all. By the objective of section 1 and the rule of S8 the wait
  wins. The stand-in never had this way, so the row of section 5 said now; it
  is corrected.
- **S4 and S7 answer the minute the credits run out**, 16:56 and 17:38, where
  the stand-in rounded to five.
- **S9 wastes 934 credits** (the remainder at 16:25) and spends nothing at
  16:40; the table's "exceeds what it throws away" holds.
- **S10 spends both resets**, the second at 00:40, both at blocks that pass
  the gate.

### 10.11 The formula as the oracle

With the price flat and the cycle ample, the window's life is
`D = w5 / pace` and the model must wait if and only if `τ < 5 h − D`. It does,
at the minute: pace 5,000 (D 2.4 h, the bound 156 min) waits at τ = 155 and
resets at τ = 156; pace 8,000 (D 1.5 h, the bound 210 min) waits at 208 and
resets at 210; paces 9,000 and 15,000 likewise. Below the bound the answer is
`AFTER_REFRESH_THEN_EXHAUSTION`, above it `NOW`.

### 10.12 The properties, and the edges

Over 4,000 random scenes (both kinds, any hour, paces from 0 to 20,000,
resets expiring at any time, stale and confirming data mixed in):

- Credits left and no reset expiring: never `USE_NOW`.
- A reset is spent only where its gain is above zero and, at a block, where
  `τ` is 30 minutes or more.
- Stale data, a reset in flight: never an action.
- Not working: never `USE_NOW` unless the reset is expiring.
- Five minutes on, with the plan shown before: the recommendation changes
  only when its way is gone, out of the top tier or put last.
- No way ends in a loop; a block of unknown end is a notice, never a plan.
- **The guarantee the owner asked for** (“到底怎么用不亏”): a Reset is spent
  only when the way that spends it buys something against keeping it, more
  tokens beyond the tolerance, or a first run two hours longer, or no wait
  at the block the owner is in; at a block it is spent only where the wait
  removed is 30 minutes at least and worth the wait caused; and a spend at
  a block never wastes a credit. The one exception is a Reset about to
  expire, used for whatever it gives back.

The edges: `τ` zero is a refresh at the moment, and the plan starts from the
next block; `τ` absent with the window empty is `BLOCK_END_UNKNOWN`; a pace of
zero resets now at any block of 30 minutes or more; at exactly 14:00 the price
is on and at 18:00 off; Saturday and Sunday are at half price throughout; a
cycle that refreshes inside the period is walked like any event.

### 10.13 The parameters, and what may move them

| Parameter | Value | Why |
|---|---|---|
| Token tolerance | 2 % | below the price effect of one Peak Hours, above the noise of the pace |
| Run margin | 2 h | the exception that spends a reset whose tokens are equal |
| Wait margin | 15 min | the rule of S8, above the noise of the pace |
| Minimum saving | 30 min | the lead of the pace alert; a shorter wait is not worth a reset |
| Expiry lead | 15 min | how long before expiry a reset is used |
| Phase average | 5 h by 30 min | one period of the window |
| Reach of a change of price | 4 h | the length of Peak Hours: a block can meet their end only from within them |
| Period | 24 h, the rest of the cycle | the figures the screen names |
| Walk | 12 blocks, 3 resets | bounds of the enumeration |

The measurements of section 8 may change three assumptions: that a Weekly
reset restarts the window's clock; that a window without a reset time opens
at its first request; that the pace holds. None changes the order of 10.8.

### 10.14 The owner's example as a surface

The owner's example computed, not judged: the window used up now, a
Five-Hour reset in hand, the refresh `τ` minutes away. One letter by cell.
**N** reset now. **R** wait for the refresh and reset when that window runs
out. **K** keep the reset. **P** wait for the half price and reset at 18:00.
Thursday 2026-11-26 at 16:20; paces in credits an hour; `τ` in minutes.

Without a boundary of price, the cycle ample (the formula: wait below
`5 h − D`, reset now above):

| pace \ `τ` | 20 | 40 | 60 | 90 | 120 | 150 | 160 | 180 | 240 | 300 |
|---|---|---|---|---|---|---|---|---|---|---|
| 1,000 | K | N | N | N | N | N | N | N | N | N |
| 2,000 | K | N | N | N | N | N | N | N | N | N |
| 3,000 | R | R | N | N | N | N | N | N | N | N |
| 5,000 | R | R | R | R | R | R | N | N | N | N |
| 8,000 | R | R | R | R | R | R | R | R | N | N |
| 12,000 | R | R | R | R | R | R | R | R | N | N |

The real prices, the cycle ample:

| pace \ `τ` | 20 | 40 | 60 | 90 | 120 | 150 | 160 | 180 | 240 | 300 |
|---|---|---|---|---|---|---|---|---|---|---|
| 1,000 | K | N | N | N | N | N | N | N | N | N |
| 2,000 | K | N | N | N | N | N | N | N | N | N |
| 3,000 | K | N | N | N | N | N | N | N | N | N |
| 5,000 | R | R | R | R | R | N | N | N | N | N |
| 8,000 | R | R | R | R | R | R | R | R | N | N |
| 12,000 | R | R | R | R | R | R | R | R | R | N |

The real prices, the cycle at 52,000 (the budget binds):

| pace \ `τ` | 20 | 40 | 60 | 90 | 120 | 150 | 160 | 180 | 240 | 300 |
|---|---|---|---|---|---|---|---|---|---|
| 1,000 | K | N | N | N | N | N | N | N | N | N |
| 2,000 | K | N | N | N | N | N | N | N | N | N |
| 3,000 | K | N | N | N | N | N | N | N | N | N |
| 5,000 | R | R | R | K | K | P | P | P | P | P |
| 8,000 | R | R | R | R | R | R | R | R | P | P |
| 12,000 | K | K | K | R | R | R | R | R | R | P |

The 12,000/240 flat-price cell and the 8,000/240 bound-cycle cell above
follow the executable `plan-check.js` reference; the previous table had
stale transcriptions. At the flat-price equality the formula selects now.

Read as the owner's question: at a slow pace the reset is spent now for any
wait from half an hour up, since the reset window lasts to its own refresh;
at a fast pace it waits for a refresh that is close and is spent now for one
that is far; a wait under 30 minutes is never worth a reset; and when the
budget binds, waiting for the half price or for the refresh keeps the reset
for a block that needs it. No cell was written by hand: the table is the
model's output over a grid of scenes (`plan-check.js` prints it).
