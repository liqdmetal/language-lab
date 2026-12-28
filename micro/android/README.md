# DarkPocket toolset

Native Android debug application, API 26 and above. The manifest requests SET_ALARM for Clock timers, RECEIVE_BOOT_COMPLETED to restore prompts, POST_NOTIFICATIONS for optional phone alerts, RECORD_AUDIO for optional foreground voice commands and READ_CALENDAR for optional availability checks. It has no network client, telemetry or model download. The launcher shows a single full-screen reply with Talk and a text field. It never sends taps or reads other apps' screens.

## Local speech (0.52)

DarkPocket is the launcher. DarkPocket Voice is its companion recognizer.
The original Android package names are preserved for in-place updates.
Tap **Hey Pocket** and say "Hey DarkPocket" or "Hey Pocket" followed by a command.
Talk, Hey Pocket and Tools dictation use only the local DarkDroid VoiceService.
Both apps need microphone permission. During a foreground listening session,
Pocket Lab binds directly to DarkDroid so it can verify the caller and use its
while-in-use microphone permission. Wait for **Listening** before speaking.
Tap **Stop** to release the session. Say **No** to decline a pending proposal. Talk and dictation listen once for up
to 30 seconds. Leaving the screen cancels capture. The recognizer receives
audio. Pocket Lab never opens a generic speech activity.

Speak requires the GrapheneOS system speech service and an installed offline
English voice. Android can fall back to a different engine, so Speak stays
off whenever another engine is visible. Changing the default alone may leave
multiple engines visible. Both services are checked for declared or granted
internet access. Missing or ineligible providers leave typing and text replies
available. No system settings are changed.

These checks apply to Pocket Lab's speech paths. Your keyboard, document
picker and any app you choose for an approved handoff have their own policies.

### Spoken review decisions

For pending shell, exchange and workflow reviews, Pocket Lab requests DarkDroid's
English review mode. On beta28 an exact Vosk refusal can skip Whisper. All other
nonempty drafts need a second pass. A positive reply requires matching words
from both recognizers. If that check fails, the proposal stays pending.
Beta27 ignores the new option and can return a first pass when refinement
fails. Ordinary commands and Tools dictation use the standard recognizer.
No recording retention is requested. Only an explicit final "confirm", "yes" or
"run" can approve. A negative partial result blocks a later positive for that
turn. Partial results may be absent, and neither recognizer is infallible.
Say "no", "cancel that" or "do not confirm" to decline. An unrecognized answer
keeps the proposal on screen for another try. Typed commands are unchanged.

### Pixel 9 Pro review trial (0.51 with DarkDroid beta28)

A desktop speaker played synthetic English replies to a pending "ten plus
twenty" calculation. Using the same app-op timing method as the baseline
below, the final run recorded these intervals from the end of playback.

| Spoken reply | Expected and observed outcome | Seconds |
| --- | --- | ---: |
| Cancel | Cancelled | 0.895 |
| Cancel that | Cancelled | 0.842 |
| Do not confirm | Cancelled | 0.871 |
| Confirm | Total 30 | 2.840 |
| No | Cancelled | 0.812 |
| Counsel | Pending, heard as Council | 2.811 |
| Maybe later | Pending | 2.554 |

One earlier trial heard "cancel" as "cancer" and left the proposal pending.
DarkDroid now also checks a few split-word drafts against an in-memory
Vosk vocabulary. These timings include polling and do not identify which
decoder handled each utterance. One trial per phrase with a synthetic
speaker cannot establish reliability for different speakers or accents.

### Pixel 9 Pro review baseline (0.50)

On a Pixel 9 Pro, a computer speaker played five synthetic replies into the
microphone, once per build. Each trial began with a typed "ten plus twenty"
and a fresh review. On 0.49 only "confirm" and "no" gave the intended outcome.
"Cancel" was heard as "can some". "Cancel that" and "do not confirm" were
transcribed correctly but unhandled. On 0.50 all five produced the intended
outcome. An additional "maybe later" left the proposal pending.

The median interval from the end of computer playback until Android's microphone
app-op stopped reporting active was about 0.88 seconds on 0.49 and 2.89 seconds
on 0.50. This includes polling and service overhead. It does not measure audio
capture duration or time to a spoken response. The small test checks decisions,
not general transcription accuracy. Run VoiceReviewChecks for deterministic
negation, conflicting partials and retry tests.

### Pixel 9 Pro voice smoke test (0.49)

A separate computer speaker played synthetic English commands into the phone
microphone. With **Speak** enabled, **Talk** captured "ten plus twenty" and
displayed both operands for review. A second **Talk** captured "confirm" and
displayed 30. Android logged GrapheneOS speech success for both replies.
"Hey Pocket, twenty plus ten" also reached review. A spoken "no" cancelled
a proposal. Some short utterances were misrecognized, including "cancel".
Check the review screen. The phone's own speaker was unreliable as a test
source. These checks establish a working path, not recognition accuracy.

[Pixel steering scorecard and reproduction steps](tests/STEERING.md)

## Version 0.47

### More ways to ask

Try **what do these prices average out to**, **how many words are in this passage** or **total the spending for every category**. Pocket can suggest an operation after a miss by matching a complete request, including the operation and the kind of data. Tap **Use**, supply fresh data and check the review before **Run**.

This fallback covers six reads with a small grammar. Extra filters, chained actions and unknown wording can still prevent a match. Asking for the difference between numbers requires a more specific operation. The new wording stays local and does not expand what can be sent to Dory, earn teaching credit or read a previous selection.

## Version 0.46

### Local suggestions first

Try **combine all of my grocery purchases** or **give me the word count for this draft**. The standard and optional builds can both offer the operation without loading weights. Tap **Use**, enter a fresh selection, check the preview and tap **Run**. These suggestions cover a fixed set of whole-selection requests for Sum, Average, Maximum, Count words, Weekdays and Category totals. Existing shortcuts, approved patterns and clarifications still take priority.

The 4B model now runs only on request. To use the teaching examples below, enable the optional expert and personal routing first. When **Local suggestion** appears, say or type **ask Dory** before tapping Use. This requests a second opinion on that phrase only. It expires after two minutes. The new read operations still require the updated opt-in. For those operations, the runner sees only the operation phrase. Only a successful Dory result can offer **Teach expert**. Local suggestions do not create Dory lessons.

## Version 0.45

### Teach Pocket to count words, count weekdays and group expenses

On the optional ARM64 build with Dory installed, confirm **enable expert** and **enable routing**. If you already opted into math, run **enable expert** again to include the new operations. The old permission stays math-only until you do.

1. Try **give me the word count for this draft**. On an eligible miss, Dory sees only **word count**. Pocket checks its answer against the whole request. Select **Use**, supply the text, review it and select **Run**. Choose **Teach expert** and confirm **Teach** to remember the wording locally.
2. Repeat with **what is the word tally for my memo**. Select **Review** or enter **expand pattern count words**, then approve **Expand** to include **number of words** and **word total**.
3. Try **get the number of words in this excerpt**. The learned rule can now suggest Count words with Dory disabled. You still provide a new selection and approve the run.

For **expand pattern weekdays**, try **weekday count for the date range** and **what is the weekday tally for my date range**. For **expand pattern category totals**, try **give me the category totals for my receipts** and **show the category breakdown for this ledger**. Supply dates or expense rows when prompted. These requests never fetch documents, read a calendar or access accounts.

Inspect **my routes**, revoke broader wording with **forget expansion count words**, or remove one lesson with **forget pattern word tally**. The rules use a fixed vocabulary. Teaching stores the operation phrase and action, without changing model weights.

## Version 0.44

Two different Dory operation words for the same calculation can unlock a wider vocabulary. This is optional rule distillation with a fixed list of supported terms. The model weights and the permissions of existing single-word lessons stay unchanged.

1. With personal routing and Dory enabled, try **combine all of my grocery purchases** and **add all of those travel payments**. For each eligible Dory suggestion, approve the operation, enter fresh numbers, review and run, then select **Teach expert** and **Teach**.
2. Select **Review** or say **expand pattern sum**. Read the additional words and select **Expand** to approve. Two runs with the same word do not count.
3. Try **total of those travel expenses**. Pocket shows the words that support the suggestion. It still needs fresh numbers and a reviewed Run.
4. Use **my routes** to inspect rules. **Forget expansion sum** removes just the wider rule. **Forget pattern combine** removes that word and its expansion. Changed or conflicting evidence blocks a pending review.

The other expansion commands are **expand pattern maximum** and **expand pattern average**. Maximum can cover maximum, largest, highest, biggest and greatest. Teaching both mean and average can cover arithmetic mean and arithmetic average. Other forms of mean remain outside that expansion.

## Version 0.43

With routing enabled, a completed Dory calculation can offer **Teach expert**. Review the operation word and action, then tap **Teach** to store that rule locally. Try **my routes** to inspect it or **forget pattern highest** to remove one. Resetting or disabling routing erases these rules. Disabling the large expert alone leaves the approved local rules available.

The micro-expert checks a bounded whole-selection grammar and the same label agreement used by Dory. This is rule distillation. Model weights stay unchanged. A rule stores only the operation word and action. It never runs a calculation, bypasses review, or creates another rule. See the [Pixel evaluation](tests/STEERING.md).

## Version 0.42

The text, date and spending experts have 124 additional labeled examples. Try **List dates at weekly intervals**, **Which weekday does the deadline land on?** or **Total my spending per group**. Supply fresh data and review the requested operation before tapping Run.

The optional Dory runner now separates finishing a request from cancelling a job. Repeated tests can reuse a job while each request still launches its own native CPU process. The Android activity continues to make a new job for each escalation.

## Version 0.41

Try **typical grocery purchases**. Pocket asks whether you mean Average or Median before considering the optional local expert. A missed request must match a whole-selection math pattern before the app can start Dory. The model must still agree with the operation. Accepting its suggestion asks for fresh numbers even after an earlier calculation. Review the values before Run.

## Version 0.40

Try **Typical value: 1 2 9**. Tap **Average** or **Median**, or answer **first** or **second**. Check the inputs and tap **Run**. The mean is 4 and the median is 2. A bare yes cannot select either operation. You can also start with **Typical value** and answer **Median: 1 2 9**.

The [clarification rules](Clarification.java) cover seven pairs of operations across six data types. Other examples include **Check the amount of text**, **Count switches by state**, **Count clickable items**, **Calculate the day count** and **Show my expense overview**. Each question starts with fresh data and expires in two minutes, including final review. Cancel before replacing supplied data.

With **enable routing**, an eligible completed request can offer **Save phrase**. Review and confirm Save to associate the phrase alone with your choice on this device. Try **Typical value** again without inline data to use that shortcut. Cancel the dialog to leave it unsaved. This action does not train a model or store the selection.

## Version 0.39

Try **Sum 7 1 4 12**, tap **Run**, then ask **What about the average?** Pocket shows the same four inputs and asks for approval again. The answer is 6. After counting enabled switches in a supplied list, try **How many are off?**

These short references require the immediately preceding approved calculation, a matching data type and a review completed within two minutes. Cancellation, another request or leaving the app outside voice capture closes the reference. This feature uses the selection already in memory. It does not read other apps or store a new history. Existing bare tool commands retain their own selection behavior.

## Version 0.38

Strong local matches now name the operation and ask for fresh data in one reply. Try **Check the quantity of words**, paste a selection and tap **Run** after reviewing it. Tap **Cancel** at the input prompt to stop. If you already have the data, try **Combine my household bills: 10 12** and review the two values before tapping **Run**. This computes a total without accessing accounts or making payments.

Weak matches still require the command by name. An inferred request expires after two minutes. Learned shortcuts and optional model suggestions keep their own approval rules.

## Version 0.37

After earlier routes miss, the [concept voter](Concepts.java) can recognize equivalent wording using [groups of related terms and the ensemble training examples](concepts.py). Try **Check the quantity of words**. Confirm a suggestion and supply fresh data. Weaker matches ask for the command by name, as in **What is the separation between extremes** followed by **Range**. A yes cannot approve that hint. Requests with unsupported filters such as **Tally nonempty rows with dates** should stop.

The [steering benchmark](tests/STEERING.md) now verifies final answers for 20 read operations with synthetic data.

## Version 0.36

When an ordinary request misses the existing experts and personal shortcuts, Pocket can now offer a read using shared phrasing rules. Try **Could you give me my word tally**, **Show the category totals please** or **Combine my household bills**. Confirm the suggestion, supply fresh data and review before running. Only supply the values to include. No filtering, calendar lookup or access to accounts is implied.

The six pairs of integer classifiers retain their weights. Their tables are compressed separately and inflated when first used. See the [on-device comparison](tests/STEERING.md) for the costs and limitations.

## Version 0.35

### Personal work preferences

Say **work preferences help** for examples or **my work preferences** to see the current settings. Review each change and tap Save. Settings stay on this device and repeat daily in local time. Each category supports one same-day interval, including its start and excluding its end. All are optional.

- **Set working hours 9 am to 5 pm** limits agenda and schedule protection proposals. **Set family time 12 pm to 1 pm** excludes that interval even if it overlaps working hours. Automatic home suggestions pause during family time and outside working hours. Scheduled reminders and explicit task-only commands such as **I have 20 minutes** stay independent.
- **Set focus time 9 am to 11 am** and **set peak energy 2 pm to 4 pm** favor sessions of at least 30 minutes when planning during either window. This breaks ties among flexible items with equal deadlines. Running tasks, urgent work and near deadlines retain priority. Length is a proxy for focus, not a measurement of energy.
- **Set minimum break 5 minutes** leaves that much separation between items in a timed agenda or protected schedule. Existing gaps count toward separation. This does not start a break timer. An unrestricted **plan my day** without working or family hours remains a ranked list.
- **Clear family time** removes just that setting. Use **clear** with any category or **reset work preferences** to remove all five. No settings grant calendar permission or change calendar events.

[WorkStyleChecks](WorkStyleChecks.java) covers saved edits, stale reviews, home suggestions, interval boundaries, travel, breaks across gaps and clock changes.

## Version 0.34

### Protect a work window

- **Protect my schedule before 5 pm with 15 minutes travel** watches a manual cutoff without reading a calendar. Omit the travel buffer if you prefer. Pocket warns when five full minutes or less remain. A manual cutoff gives no information about when you will be free afterward.
- **Protect my schedule** or **protect my schedule with 10 minutes travel** uses the same optional Android calendar permission as Calendar agenda. The view checks visible calendars again approximately every 30 seconds while open and focused. Automatic updates are silent. Typing pauses checks. Tap **Stop**, say **stop schedule protection**, submit another command or leave the view to end monitoring. No background service or alerts.
- **Now** uses the agenda ranking and remaining whole minutes. Work in progress comes first. If a running task can no longer fit, Pocket recommends reviewing the timer. It never pauses one automatically. The priority warning counts running, overdue, due-today and urgent work outside this window.
- **Later today** proposes whole tasks or mission sessions in the earliest remaining gaps through local midnight, subtracting travel time and previously proposed work. **Review** lists work without a fit or estimate. Suggestions use calendar availability alone, which may include personal time. Nothing is booked, moved or marked done.

[ProtectionChecks](ProtectionChecks.java) covers changing budgets, priority warnings, active timers, overlap handling, shared gap capacity and spoken privacy.

## Version 0.33

### Plan before an appointment

- **Agenda before 5 pm with 15 minutes travel** uses your cutoff alone, with no calendar permission. The buffer is optional. Clock times must be later today. **Refresh** keeps the same cutoff.
- **Calendar agenda** or **What should I get done before my next appointment?** requests a read of visible Android calendars. On first use, review the explanation, tap Continue and grant Android calendar access if desired. Ask again after granting. Revoke access in Android app permissions. **Calendar help** lists examples.
- **Calendar agenda with 15 minutes travel** reserves that much time before each timed event, including tomorrow if travel starts today. You supply the estimate. Pocket does not read location or calculate routes. **Refresh** or **replan my day** checks again. A new ordinary **plan my day** switches back to manual planning.
- Only whole minutes before the next busy block or local midnight are offered. If already busy, Pocket shows the next usable gap today. Overlapping blocks are flagged. Busy all-day events use local dates. Tentative events block time. Hidden, canceled, declined and free events do not. Results reflect what the phone has synced.
- Android's read permission is broad. Pocket queries occurrence times and availability flags only, off the UI thread, without saving event rows. It never requests calendar write access. Plans are previews and no background calendar checks are scheduled.

[AvailabilityChecks](AvailabilityChecks.java) covers interval logic. [CalendarDeviceChecks](CalendarDeviceChecks.java) uses Android MatrixCursor with synthetic events and requires no calendar data.

## Version 0.32

### Plan tasks and missions together

- **Plan my day** shows all open tasks and unfinished missions in priority order. Each mission contributes one session. The total includes only known estimates.
- **Agenda for twenty minutes** or **agenda until 3 pm** shares one budget across both lists. A running task goes first. If its remaining effort is unknown, exhausted or too long, resolve it before planning more work. Otherwise Pocket takes each whole item that fits in order, showing skipped items and missing estimates separately. It favors priority over filling every minute.
- Overdue work precedes work due today, then urgent tasks, tomorrow's work, stalled missions and other work. Urgency breaks ties within overdue and today. Pocket uses recorded task pace and time already worked. With learning enabled, time-of-day preferences break ties among lower-priority items with equal deadlines.
- Tap **Refresh** or say **refresh agenda** or **replan my day** to reread progress and use only full minutes left in the original window. The window lasts for this activity and expires at the end of the local day at the latest. Starting a new agenda leaves task-only time plans unchanged.
- Agendas are explicit requests, including when automatic mission suggestions are off. Speech gives totals only. To act, use **start task 1** or **resume mission atlas** and review as usual. The agenda does not consult a calendar, schedule alerts or execute steps.

[AgendaChecks](AgendaChecks.java) measured a 1.632 ms median and 4.893 ms p95 on the Pixel over 100 warm trials with 100 synthetic tasks and 20 missions. This includes decoding in-memory records and building the report, excluding storage I/O, UI and speech.

## Version 0.31

### Coordinate missions

- **Set mission atlas due tomorrow** accepts today, tomorrow, a weekday or YYYY-MM-DD. **Estimate mission atlas 15 minutes** sets a session length. Confirm each edit. Use **set mission atlas due none** or **estimate mission atlas none** to remove a value. These settings survive progress updates and do not change the last progress date.
- **Mission briefing** lists missions and their next actions. **Stalled missions** filters for at least three calendar days without a progress update. **Resume mission** picks the top unfinished mission. Overdue, due today and due tomorrow come first in deadline order, then stalled missions, then the rest. Within each group, earlier deadlines, older progress and alphabetical names break ties. Missing deadlines sort last within the group.
- **Missions for 20 minutes** lists individually feasible alternatives using the session estimates you supplied. Missions without estimates are excluded. The Resume button rechecks the recommendation and expires after two minutes. It opens a plan for review.
- **Enable mission suggestions** opts in to silent home cards for stalled or near-due work. Existing task suggestions and active timers take precedence. Daily briefings show mission counts and the top next action. Spoken daily briefings include mission counts only. General time plans may show a mission as an alternative. **Quiet today** pauses automatic suggestions for the day. **Disable mission suggestions** turns off these additions without changing saved missions.
- To use an existing daily briefing prompt, open it from **due**. To create one, try **schedule morning briefing daily at 8 am** and review the schedule. Mission deadlines alone create no reminders or notifications.

[CoordinationChecks](CoordinationChecks.java) measured 1.097 ms median and 1.171 ms p95 for ranking and composing a briefing from 20 synthetic missions over 100 warm Pixel trials. These timings exclude storage, rendering and speech. Typed checks verified the home card, daily briefing, plan review, and a 15-minute estimate excluded at 10 minutes and included at 15.

## Version 0.30

### Continue a mission across days

Try **new mission atlas to sum then count words**. Confirm the actions and local storage, tap **Resume**, then **Start plan**. Run Sum with sample numbers. Say **pause mission** and later **resume mission atlas**. The remaining word count asks for fresh text. **Save mission atlas** can also capture a temporary plan at its outline or a step review.

- **Missions** lists progress and next actions. **Resume mission** suggests the highest-ranked unfinished mission. You still review the plan before it starts.
- Approved actions update the checkpoint. **Replan** and **replace input** update a saved mission only after **Accept changes**. Pausing or leaving the app drops pending reviews. Completed missions show their status without rerunning.
- Independent completed steps stay done. If an unfinished step needs previous data, the outline explains where to restart. For example, an interrupted category comparison needs the expense rows again. Relative dates refer to the new session. A calendar handoff needs separate review and is never recorded as a completed calendar event.
- **Forget mission atlas** requests confirmation to remove that record. Projects, tasks, workflows and other missions are unaffected.

A mission holds up to four supported planner actions. Use one or two non-sensitive words for the name, each 2 to 16 letters. The limit is 20 saved missions including finished ones. App-private preferences store the name, action IDs and links, last progress date, completed step count and optional deadline and session estimate. They exclude goal text, input, results and approvals. No background worker runs missions. See **mission help**.

[MissionChecks](MissionChecks.java) tests simulated restarts across dates, independent and linked steps, revisions, expiration, corruption and deletion. A typed Pixel check confirmed that after a cold app restart the two-step sample resumed at Count words, completed and could be removed.

## Version 0.29

### Change a plan in progress

Use these commands in a temporary goal plan. Saved workflows and teaching sessions keep their original order.

- **Replan median** replaces all unfinished steps with Median. Try **review my numbers**, start the plan, provide numbers and run Sum first. The revised outline marks Sum done. **Accept changes** brings up a fresh review for Median. **Run** is separate. To switch tools, try **replan median then count words**. Pocket asks for new text after the calculation.
- **Replace input** returns to the step that collected the current selection and clears the dependent approvals. Accept the revision, enter corrected data and review each affected step again.
- If a spending comparison lacks one month, supply both months or choose **Use available rows**. Pocket proposes category totals only, explicitly dropping the comparison and any reminder. Accept the change, then review before running.

New goals use the same limited vocabulary and four-step limit as the planner. An unsupported revision closes the plan. While Pocket is asking for document text, a phrase like ?replan median? is treated as document content. Wait for the review screen to revise. Revising a plan does not extend the two-minute lifetime of its source data.

**Enable plan learning** asks permission to rank three choices for **review my spending** by how often you complete them. These are comparisons, largest category totals and recurring charge checks. Only local counts up to 99 per option are retained. No option runs automatically. **Plan preferences** shows counts. **Disable plan learning** erases them. This setting starts off and is independent of saved workflows and shortcut learning.

[ReplanChecks](ReplanChecks.java) measured revising the remaining steps to Median after Sum on a Pixel 9 Pro. In 100 warm trials the median was 75 microseconds and p95 was 98 microseconds, excluding speech, rendering and executing the calculation. Typed device checks covered input correction, fallback without a reminder, preference ranking and erasure.

## Version 0.28

### Plan from a goal

Try **planning help**. The offline planner recognizes a limited English vocabulary, builds a temporary sequence of up to four approved actions, and shows the required inputs. Say **start plan** or tap **Start plan** to supply fresh data. Each action has its own review. **Cancel** closes the plan. Nothing is saved as a workflow.

- **Review my spending** asks which analysis you want. **Find my largest category total** adds Category totals before Maximum and passes only the amounts.
- **Compare my spending with last month and remind me tomorrow** asks for both months before the first calculation. Enter YYYY-MM-DD amount category rows separated by semicolons. The comparison uses only supplied rows. The calendar draft requires separate review and manual saving in Calendar.
- **Check my document for dates and duplicate lines** uses one pasted selection for both reads. **Review my deadline** asks for two dates and proposes calendar days, weekdays and the due day.
- **Plan workflow sum and average then count words** reuses the numbers for Average and asks for text before Count words. **Check my page** and **check my controls** work on labels or states you enter. Pocket cannot inspect other apps.

[GoalPlanner](GoalPlanner.java) matches complete clauses. The workflow engine checks input compatibility and rejects unsupported clauses, duplicates, invalid order and overlong plans before starting. Plan offers expire in two minutes and plans close on a date change. The planner runs independently of Dory and the personal routing setting.

[GoalChecks](GoalChecks.java) measured 128 microseconds median and 149 microseconds p95 on a Pixel 9 Pro for the spending comparison and reminder request across 100 warm trials. This measures parsing and producing a plan preview, excluding speech, screen rendering and execution. Typed checks verified clarification, missing-month recovery, linked results and calendar cancellation.

## Version 0.27

### Link reviewed steps

Start with **learn workflow monthly** and choose **category totals**. Enter up to 12 expenses as YYYY-MM-DD amount category, separated by semicolons or new lines. Include this month and last month. After reviewing and running the totals, enter **compare months and remind me tomorrow**. Approve the comparison. This ends the example. Repeat with different rows and confirm Save.

On **run workflow monthly**, supply the rows once. Review the totals and comparison separately. The summary uses net spending from supplied entries for the current and previous calendar months, including refunds. Both months must be present. **Review** shows a proposed 30-minute calendar draft for tomorrow using your preferred time. **Continue** opens Calendar where you can set alerts and save. No event is created by teaching or replay alone. The title includes only the review topic and months.

| During teaching | Input for the next review |
| --- | --- |
| **Average on same data** after Sum | The same numbers. This suffix also works between compatible reads in the same mode. |
| **Maximum on totals** after Category totals | One net amount per category, excluding labels. Sum, Average, Minimum, Median and Range also work. |
| **Compare months** after an expense read | The same rows. This ends the workflow without a reminder. |

The two demonstrations must match in action order and input source. Links use only the preceding approved step. A linked step cannot include new inline values. Saved workflows store the name and action identifiers with their input sources. Values, labels, results and approvals stay out of the saved record. Earlier workflows continue to request fresh input for independent steps.

[ChainChecks](ChainChecks.java) covers changed workflows, missing periods, year rollover, expired comparisons, refunds and invalid links. A typed Pixel check verified replay after a cold restart, a difference of 7.00 on 32.00 versus 25.00, calendar review cancellation and workflow deletion.

## Version 0.26

### Learn a workflow by demonstration

Use **workflow help** in either build. No model or personal routing setting is required. Try this with synthetic inputs.

1. Enter **learn workflow weekly**. Enter **sum** and then **12 18**. Review and tap **Run**.
2. Enter **count words**, then **sample note**. Review and run. Tap **Finish example**.
3. Demonstrate Sum and Count words again in that order with different inputs for each. Confirm **Save** after reviewing the name and actions.
4. Say or type **run workflow weekly**. Supply fresh numbers, review and run, then supply new text, review and run. **Cancel** closes the session. **Workflows** lists saved actions. **Forget workflow weekly** asks before deleting.

Use two to four distinct actions from the [workflow vocabulary](Workflow.java). The fourth action ends the first example automatically. During teaching, an action and input may share a line, such as `sum: 12 18`. By default each step is an independent read. Use the explicit links above to share validated data between steps. This version excludes writes, handoffs, searches with stored arguments and budget reports requiring a stored limit.

The app keeps first-example inputs in memory temporarily to check for duplicates. It saves only the workflow name and ordered action identifiers in app-private preferences. Choose a non-sensitive name of one or two short English words. Up to 20 workflows can be saved. Resetting personal routing leaves workflows intact. A pending review expires after two minutes. Leaving the app outside a recognition request closes the session.

[WorkflowChecks](WorkflowChecks.java) covers all six modes, invalid saved actions, stale approvals, changed input, duplicate examples and cancellation. On a Pixel 9 Pro the typed Sum and Count words sequence survived a cold restart, ran on fresh input, and stopped matching after deletion.

## Version 0.25

### Teach a pattern with two examples

Both builds support this feature offline. Type **enable routing** and confirm. Try the following using sample text.

1. Type **teach scan my memo means text brief** and confirm. Enter **scan my memo**, accept the shortcut, supply text, review and run. Tap **Learn pattern** and confirm.
2. Type **clear** to discard the selection. Repeat with **teach scan my draft means text brief** and **scan my draft**. Approve the second example separately.
3. Try **scan my notes**. Pocket shows both sources. **Use** asks for fresh input, and **Run** still needs review. No automatic file access occurs.

Use **scan**, **review**, **check** or **inspect**, followed by **my** and one noun below. Each verb learns separately within each row. Choose the same action for two different nouns.

| Expert | Nouns | Supported actions |
| --- | --- | --- |
| Documents | memo, draft, notes, document, outline, transcript | Text brief, Count words |
| Deadlines | timeline, window, interval, span, timeframe | Deadline brief, Days between |
| Spending | receipts, purchases, charges, payments, bills | Spend report, Category totals |

**My routes** shows progress. Disagreeing shortcuts pause a pattern. **Forget scan my memo** removes one source. **Reset routing** keeps shortcuts and clears example flags and counts. Repeated runs of one shortcut count as a single example. Suggestions cannot train themselves. Built-in commands, shortcuts and the existing ensemble retain priority. The router rechecks both sources before accepting an offer and running a selection. It stores no selection, result or approval to run future actions.

[PatternChecks](PatternChecks.java) exercises all six operations. On a Pixel 9 Pro, routing **scan my notes** with six source shortcuts took 726 microseconds median and 790 microseconds p95 over 100 warm trials after 10 warmups. This measures Shell.submit only. Speech, preferences loading and screen updates are excluded. A typed device check verified the one-example miss, two-example suggestion and fresh input prompt. No neural weights change.

## Version 0.24

### Learn from an approved Dory suggestion

On the optional ARM64 build, import the verified model, then use **enable routing** and **enable expert**. Try **give me the highest of those payments**. Accept Maximum, enter numbers and tap **Run**. Select **Teach expert**, then **Teach**. Try **highest of my shopping expenses**. Pocket should now suggest Maximum locally and still request new numbers and final review. The older Save phrase option remains available for eligible shortcuts.

Try **disable expert** followed by **combine my travel expenses**. Pocket identifies the source phrase and asks whether to use Sum on **all** values. It does not fetch or filter purchases. Inspect the selection before running. **My routes** shows the operation word. **Forget combine my grocery purchases** removes that source. Resetting or disabling routing erases learned patterns and counts while keeping shortcuts.

This is example-based rule distillation. No weights change. The only additional persisted state is a consent bit in the shortcut count record. [Distill](Distill.java) recognizes a limited English grammar with the same operation word and one replaceable noun group. [Router](Router.java) checks for conflicts and requires independent agreement with Sum, Average or Maximum. Built-ins, shortcuts and the ensemble have priority. Learned suggestions cannot grant themselves training credit. A pending match is checked again at approval and expires after two minutes.

On a Pixel 9 Pro, the typed grocery request reached a Dory suggestion in 4548 ms. After Save + learn, the travel request reached a learned suggestion with escalation off and stopped matching after the source was forgotten. [DistillChecks](DistillChecks.java) timed the travel request inside Shell.submit with one saved example, 10 warmups and 100 repeats. Median was 2505 microseconds and p95 was 2645 microseconds. This excludes input, preferences loading, UI rendering and speech. These synthetic examples test behavior, not broad language accuracy.

## Version 0.23

### Optional on-device escalation

The standard APK keeps the small router. The optional ARM64 build can start Dory 2.0 4B after a miss. Type **expert status** to check installation. Use **import expert** to pick the local Q4_K_M GGUF matching the [recorded hash](tests/ROUTING-4B.md). Import verifies SHA-256 and needs 2.76 GB for a separate private copy. Confirm **enable expert** to opt in. **Disable expert** keeps the copy. **Remove expert** deletes it after confirmation and leaves the original intact.

Try **combine my grocery purchases**. The model receives only a short English phrase from a limited vocabulary. It gets no numbers, saved data or history. It cannot retrieve purchases or filter rows. It can suggest Sum, Average or Maximum over the entire selection. A matching operation word is required independently. Check **Use**, supply numbers if needed, then check the selection before **Run**. Unaccepted suggestions expire after two minutes. With **enable routing**, you can separately confirm **Save phrase** after a successful calculation. The shortcut then takes precedence on the next request.

Each attempt starts a four-thread CPU process without a server. Tap **Cancel** to stop it. The runner waits up to 35 seconds. Pocket skips escalation in power saver, under low memory, with less than 4 GiB available, or under severe thermal pressure on Android 10+. The normal router works without weights.

For the optional build, follow the standard build prerequisites below on Linux x86-64. Install CMake and Ninja, set ANDROID_NDK_ROOT to NDK r27d and LLAMA_SRC to a Dory-capable llama.cpp checkout (tested revision c7a2009584dce855eb7dece379010e89f1ceb521). From the repo root run `sh micro/android/build-expert.sh` instead of the standard build script. This targets Android 9+ ARM64 with dotprod, i8mm and fp16. The APK contains the runner and its license. Supply the weights separately.

On a Pixel 9 Pro, three synthetic typed requests reached **Use** with Sum in 4556 ms (combine my grocery purchases), Average in 4752 ms (typical grocery purchases) and Maximum in 4652 ms (highest grocery purchases). Times cover starting the process through receiving the suggestion. These single trials do not establish accuracy or voice latency. The fallback exceeds the 200 ms target. A separate manual check verified cancellation and shortcut reuse after reviewing 12 and 18 and saving the phrase.

## Version 0.22

**Enable routing** turns on personal routing after confirmation. It is independent of task learning. The console adapts across numbers, web elements, phone controls, text, dates and expenses.

1. Say **morning check**, then **I meant average** if Pocket does not recognize it. Approve the shortcut. You can also say **teach morning check means average**.
2. Ask for **morning check**, accept its meaning, enter numbers and approve the calculation. After two completed runs, the exact phrase goes directly to data entry or plan review. Execution still requires approval.
3. Try **please morning check**. A polite wrapper or one internal letter swap can suggest a learned shortcut. Variants always ask first. Stale or changed personal routes need a fresh request after two minutes or a conflicting edit.

After a supported model suggestion runs, **Save phrase** lets you review and save the wording and count that run. Inferred phrases are never saved automatically. Built-in commands take precedence. The router only targets read-only operations and never dispatches a timer, external action or task change.

**My routes** shows usage counts (capped at 99). Local routing preferences store the taught shortcut key, action index and count, with no input selections or answers. **Reset routing** erases counts. **Disable routing** erases them and turns off adaptation. Both keep taught shortcuts. **Forget morning check** removes that shortcut and its count. Tools also clears counts when editing or forgetting shortcuts.

## Version 0.21

**Enable learning** asks for confirmation. It works independently of automatic home suggestions. Ask **suggest something** to try it.

- A confirmed start of the suggested task counts as a start. Canceling, ignoring a suggestion or choosing Quiet today has no effect on learned preferences.
- **Later** or **not now** sets the suggestion aside for 15 minutes. **Skip this** sets it aside for five. Tap **Next** for another suggestion. These pauses work even with learning off, expire at app restart and never change deadlines or reminders.
- **My habits** shows local counts for each part of the day (before noon, noon to 6 pm, evening) and estimated work length (up to 10, 11-30, over 30 minutes). Tasks without estimates contribute no counts. After three responses in a bucket, starts raise its score, while skips and postponements lower it. Counts halve at 24 responses to adapt to changing preferences.
- Learned scores only break ties between tasks with matching deadlines and urgency. Active timers, project scope and time limits still take precedence. A suggestion influenced by the scores says **Based on your choices**.

Only aggregate counts and the opt-in flag are saved in learning preferences. Temporary task IDs for pauses stay in memory. **Reset learning** clears counts and temporary pauses. **Disable learning** also turns learning off. Both require confirmation. Neither changes measured pace, tasks or the home-screen setting.

## Version 0.20

Ask **suggest something** for one task or **suggest something for 15 minutes** to start a new time window. A time limit excludes tasks without a usable estimate and accounts for your measured pace. Asking without a duration uses the current plan window and project scope, if any.

**Enable suggestions** opens a confirmation. Once enabled, Pocket can show one private task title on its own home screen at launch and refresh that screen while idle. Automatic suggestions are silent and off by default. There is no new background service, calendar access or notification.

- A live timer comes first. Pocket offers status or a chance to resume a paused task. Starting or resuming always requires confirmation.
- Otherwise Pocket prioritizes overdue, due-today, urgent and due-tomorrow tasks. It can also surface unfinished work from earlier days and tasks in the last saved project. That project breaks equal deadline and urgency ties.
- **Quiet today** hides automatic suggestions through the current local date. Direct requests and existing reminders still work. **Disable suggestions** removes the setting and quiet date. **Suggestion help** lists commands.

The time shown is an estimate. The shortcut rechecks the task before review. A tap within the first minute can still review an exact fit, with a warning if it may overrun.

## Version 0.19

Pocket can resume a project after a restart. Try these commands in order.

1. **Remember project Atlas as Draft ready for review**. Check the note and tap Save.
2. **Add task check draft due tomorrow takes 10 minutes in group Atlas**. The group name links existing and new tasks to the project.
3. **Set project Atlas to 20 minutes** to set a preferred planning window.
4. **Where did I leave off?** opens the last saved project. **Resume project Atlas** picks a specific one. The screen shows the saved note, live deadline counts and next task. Spoken replies omit the saved note.
5. **Plan project Atlas** uses the preferred window. Replanning and asking for something quicker stay in the group. **I have 20 minutes** returns to planning across all tasks.

After running a console calculation or spending comparison, say **save that for project Atlas** within two minutes. Review the proposed text before replacing the previous note. Results become plain text. Resuming never runs a command or restores an approval.

**Projects** lists names and dates. **Clear** resets the conversation. **Forget project Atlas** removes the checkpoint and preference after confirmation. It leaves grouped tasks and their timing records intact. If you forget the last saved project, resume another by name.

Up to 20 projects with one note of up to 300 characters each are stored in private app preferences without additional encryption. Android backup is disabled. Avoid secrets. The feature saves only what you explicitly approve. Keyboard and speech providers may process your input.

## Version 0.18

Ask **Check my spending this month, compare it with last month, then remind me Friday to review it**. You can also ask each part separately.

1. Paste up to 12 expenses in one currency, separated by semicolons or newlines. For example, in January 2027 use `2027-01-01 14.50 food; 2026-12-03 20 food; 2027-01-01 -2 refund`. An approved spending selection can be reused. There is no bank connection.
2. Check the calendar months and row counts, then tap **Run**. Totals include only supplied rows in each month, including refunds. The example shows 12.50 against 20.00, or 7.50 less. Missing months never count as zero.
3. Tap **Review** or say **review calendar draft**. A weekday uses the next occurrence at your preferred reminder time, initially 09:00. You can specify **Friday at 3 pm**. **Continue** opens a one-time 30-minute draft. Choose an alert and save in Android Calendar to receive a reminder.

After a console calculation or report, try **remind me Friday to review it** or **put that on my task list due tomorrow**. Only a generic topic and any report months go into the title. Task changes require confirmation. References expire after two minutes, a date change, an unrelated command or leaving the screen except for voice input. **Clear** also removes the selected rows.

## Version 0.17

Ask **what's next** or **I have twenty minutes**. The suggested task or the plan's **Start with** task becomes the subject of a short follow-up.

- **Actually, move that to tomorrow and give me something quicker** shows a date change for review. Confirm to save it and see the highest-priority shorter task that fits the remaining window. Cancel keeps the old date.
- **Something quicker** compares estimated work left, including learned pace and stopwatch progress. A missing estimate is never treated as zero work.
- **Start it**, **make it ten minutes**, **prioritize that** and **mark that done** use the latest recommendation or saved open task. Review still requires a tap. Use a number to delete a task.

The reference lives in memory for two minutes. An unrelated command, a changed task, a new day or leaving the screen (except for voice input) invalidates it. A multi-task briefing or plain list has no default target. Ask **what's next** to establish one.

## Version 0.16

Tap **Talk** and say **I have twenty minutes**. Turn on **Speak** for spoken answers. Alternatively, tap **Hey Pocket**, review the provider and consent, then say **Hey Pocket, I have twenty minutes**. Listening ends after one command, two minutes, eight attempts or leaving the screen. DarkDroid receives nearby audio during listening, including before the phrase.

1. Try **add task check draft takes 15 minutes in group reviews** and confirm.
2. Tap **Start** on a plan or say **start task 1** with the correct number. **Timer status**, **pause**, **resume**, **finish** and **stop timing** manage one stopwatch. Finish needs at least one minute. Alternatively use **finished task 1 in 25 minutes**.
3. **Replan** uses whole minutes left in the current session. Pauses consume the time window but do not count as work. The stopwatch survives leaving the app and expires on reboot or after 24 hours of work.
4. **My pace** shows measured tasks. After three completed samples with estimates in the same group (or same ungrouped title), planning multiplies the estimate by the median actual-to-estimated ratio, bounded to 50%-300%, rounding up. Original estimates stay intact. **Reset pace** removes recorded durations after confirmation.

## Version 0.15

**I have twenty minutes** builds a private plan from the open tasks you have estimated. **What fits in 20 minutes** does the same thing. **Plan until 3 pm** counts full minutes left until that local time today. It rejects past times and ambiguous clock changes. The plan is a snapshot. Ask again when your available time changes.

- **Add urgent task review invoice due today takes 12 minutes**
- **Add task call supplier takes eight minutes**
- **Estimate task 1 at 15 minutes** changes an existing estimate after review. Use the actual number from **tasks**.
- **Plan for half an hour** or **what can I finish in 1 hour** accepts whole-minute durations from 1 to 1440 minutes. No calendar, model download or network is needed.

[TimePlan](TimePlan.java) chooses complete tasks within the budget. It maximizes the count of urgent overdue tasks first, then other overdue tasks, urgent tasks due today, other tasks due today, remaining urgent tasks, tasks due tomorrow, then everything else. Ties favor earlier deadlines and lower task numbers. It can leave time free. For example, 8 and 12 minutes fit a 20-minute window together, while a 25-minute urgent task remains flagged for attention.

The plan shows up to three important omissions and counts missing estimates. Tasks saved before this update remain available without estimates. Estimates are supplied by the owner and should include setup or travel. The planner neither checks external availability nor starts a timer. Marking a task done requires a separate confirmation. Enable Speak to hear the plan summary.

[TimeChecks](TimeChecks.java) checks legacy records, parsing, priority, deadline handling and completion. It compares the planner against every subset of 128 seeded eight-task lists and exercises the 100-task limit.

## Version 0.14

**Brief me** opens the daily briefing. It counts open, overdue, carried-over and completed work, shows the first three open tasks with reasons, and includes up to three other Pocket Lab prompts awaiting review. **What's next** focuses on the top task. The briefing reads only tasks and reminders you entered here. It cannot see your inbox, contacts or external calendar.

Try these at the prompt or with Talk.

- **Add task call supplier due tomorrow** or **add urgent task check invoice due Friday**. Review the title and date, then confirm. A weekday means the next occurrence including today. You can also use YYYY-MM-DD or skip the deadline.
- **Tasks** lists open tasks. **Completed tasks** shows finished items. Use the stable number shown beside a task. For task 1 try **done 1**, **reopen 1**, **move task 1 to Monday**, **prioritize 1**, **unprioritize 1** or **delete task 1**. Each change needs a tap. Reviews expire after two minutes or when the date or list changes.
- **Schedule morning briefing daily at 8 am** or **schedule morning briefing on Monday** sets an optional review prompt. **Unschedule morning briefing** removes it. The prompt follows the alert settings below. Open it from **due**. Viewing the briefing acknowledges its prompt, leaving other reminders and tasks alone.
- **Task help** shows examples.

[Task ordering](Staff.java) is deterministic. Overdue items come first, then items due today, other urgent work, tomorrow's tasks and the remaining list. Within a group, urgent items precede ordinary ones, followed by earlier deadlines and lower task numbers. Tasks with no date sort last within their group. Titles are treated as text, even if they look like commands.

Tasks are stored in private preferences with no additional encryption. Keep up to 100 tasks including completed items. **Clear** resets the conversation and leaves tasks intact. Task titles appear in replies and are omitted from background notifications. Your keyboard or speech provider can still receive what you enter.

## Version 0.13

Start with **schedule help**. Prompts stay in the app by default. Type **enable alerts**, confirm, and allow notifications if Android asks. **Disable alerts** returns to in-app prompts. A phone notification says only that a reminder is ready for review. Tap the due count or type **due** to see the names. Opening the list does not run anything.

- **Remind me every day at 7 am to stretch** creates a recurring personal reminder. Choose it when due and mark it done. **Unschedule stretch** stops future reminders.
- **I prefer reminders at 8 am** changes the default for new schedules. **Remind me every Monday to water plants** uses that time. The initial default is 09:00 local time. A confirmed change leaves existing times alone.
- Immediately after saving a timed prompt, **no, make that 8:30 am** changes its time or **no, make that Friday instead** changes its weekday. Each replacement requires confirmation.
- For a routine named weekly from the example below, try **schedule weekly on Monday at 9 am**, **schedule weekly daily**, or **schedule weekly on change**. The last option prompts when its named input changes in Pocket Lab. Review the latest data, run the routine and approve any handoff separately.
- **Schedules** lists prompts. **Unschedule weekly** keeps the saved routine. Replacing a routine or deleting it or its input removes the associated schedule. There is one schedule per name and a limit of 32. Personal reminder names use up to 48 English letters, digits and spaces.
- After a short unmatched phrase such as **morning check**, try **I meant average**. Confirm to save the phrase as a shortcut. This corrects a local lookup without retraining the model. **Forget morning check** removes it.

[Schedule](Schedule.java) uses local wall time. The first occurrence wins during a repeated hour. Spring clock gaps shift the time forward. [Prompts](Prompts.java) uses one inexact alarm when phone alerts are enabled, with a requested 15-minute window. Android may delay it further. These reminders are unsuitable for time-critical tasks. In-app checks run on resume and once per minute while open. Due items expire after 12 hours. The receiver restores scheduling after reboot, app updates and clock changes. Reopen the app after a force stop.

Schedules live in private preferences and survive **clear**. They are not encrypted separately. Use **unschedule** to remove a prompt. The app never runs a routine, speaks, or sends results from the background. An external speech provider may receive spoken commands.

## Version 0.12

Try this sequence at the prompt. Review each save, then tap **Run** on the routine preview.

```text
remember numbers groceries as 12 8 4
remember routine weekly as sum and average using groceries then remind me tomorrow at 3 pm
run routine weekly
```

The result is 24 total and 8 average. A separate confirmation offers a calendar draft with just the labeled results as its title. Choose an alert and save in Calendar. The name weekly does not schedule background work. Each run resolves tomorrow in the device time zone and reads the latest saved numbers. Replace them with **save 42 as groceries** or another **remember numbers** command.

- **sum using groceries then save result** offers the Android file picker after calculation. Review the exact text before exporting. A file provider may sync it online.
- **remember note errands as Buy apples** and **count words using errands** treat saved text as data. Only word and nonblank line counts are available on saved notes.
- **remember dates trip as 2028-05-01 2028-05-12** and **days between using trip** reuse a date pair.
- **memory help**, **memories**, **recall groceries** and **forget memory groceries** show examples, list names, display one entry and remove one entry. Forget a routine separately. If its source is absent, it stops.

[Personal memory](Memory.java) is opt-in, stored in private Android preferences without additional app encryption. Avoid secrets. Voice input may reach your speech provider. Memory prompts are omitted from scrollback and their contents are shown in a protected dialog. Results and handoff previews appear in the conversation and may be spoken when enabled. **Clear** removes conversation state, leaving saved entries intact. Memory commands reset the active selection. Up to 32 entries share one namespace. Use one to four English words, at most 32 characters. Values are limited to 512 characters and numeric lists to 12 items.

A saved routine references one named input, up to four compatible reads and at most one optional file or calendar handoff. Routines cannot call one another. A changed memory snapshot or a review older than two minutes blocks approval. Leaving the app dismisses pending memory dialogs. Returning from the file picker rechecks freshness before writing. A provider may already have created an empty file.

The build includes [workflow checks](MemoryChecks.java) and [12 additional unsupported requests](tests/scope_rejections.tsv) supplied by Freebuff. The earlier 60-phrase evaluation is described below.

## Version 0.11

Use these commands by voice or keyboard. External actions and nickname changes require a separate **Continue** tap. No model can generate a handoff. Typed or recognized commands go through [Owner](Owner.java), independently of the read-only Quod rules.

- **Teach morning check means average** saves a local shortcut shared with Tools. Say **morning check**, accept its meaning and review the selection. Use **forget morning check** to remove it. Teaching changes preferences, not model weights.
- **Sum then average then median 2 4 9** shows three steps for one approval. Up to four compatible reads can share the same data.
- **Save result** previews the last calculation before opening the Android text file picker. The provider you select may sync the file online.
- **Timer five minutes** asks Clock to set a timer. The handler may start it immediately after approval.
- **Remind me tomorrow at 3 pm to call the shop** or **event 2028-05-12 14:30 Team meeting** opens a 30-minute calendar draft in the device time zone. Choose an alert and save in Calendar. This app cannot verify completion. The reminder shorthand accepts today or tomorrow, digits for the hour and am or pm.

### When to clarify

[Calibration](calibrate.py) groups identical token features across all six modes. Each group is held out together in six deterministic five-fold partitions. Both classifiers must agree in just one domain. The smaller normalized score gap sets the strength of a matching vote. The build picks a separate margin for each domain above its observed errors with a floor of 16. Only groups with at least two content words qualify. A domain needs five distinct qualifying feature sets to rely on the margin alone. Below this engineering floor a strong concept vote or whole-request rule must corroborate the ensemble for direct input. Weaker hints require naming the action. These tiers are decision rules, not probability estimates.

In the 60-phrase regression, 11 supported requests reached review without restating the action, 13 more reached review after the harness repeated the exact suggested name, six missed and all 30 negatives stopped. The harness supplies data and accepts matching suggestions. It does not simulate speech transcription errors.

### Separate developer shell experiment

Run the following in a writable Android shell with Pocket Lab installed and the [probe dependencies](tests/ROUTING-4B.md) available. The app never starts a server. This developer command runs separately on the phone.

```sh
sh warm_probe.sh "$SERVER" "$DORY" 1 0 --suggest
```

Enter a short English request without figures or private data. [ExpertCli](ExpertCli.java) checks a fresh console first. The probe loads the model only after an eligible miss and only returns Sum, Average or Maximum when an independent keyword matches. Type the proposed action into Pocket Lab to review it. The shell does not access app history, nicknames or selections. The filters cannot guarantee a correct interpretation.

On one Pixel, Dory suggested Maximum for "please find the highest number in this dataset". Inference alone took 3.35 seconds. Two grocery prompts yielded no usable suggestion. "Email the average" stopped before loading. These are smoke checks only.

## Command prompt

Type **add twelve and eight**, check the selected values and tap **Run**. Try **average** to reuse them. **Help** lists examples. **Cancel** drops a pending request. **Clear** also removes console history and the current selection. Each new answer replaces the previous one. **Tools** opens the separate editor for imports, teaching, reports and routines.

Tap **Talk** to give one command to DarkDroid. Check the plan, then tap **Talk** again and say **confirm**, or tap **Run**. **Speak off** opens an opt-in for spoken replies using an installed offline English voice. GrapheneOS Speech Services receives reply text. The console has no always-on listener, general shell access or automatic control over other apps.

### How a draft is chosen

1. [Shell](Shell.java) parses commands and data. [Engine](Engine.java) uses explicit rules and the existing learned trees for basic numeric, web and phone actions. The console asks for missing data. A follow-up can reuse the current selection in the same mode.
2. For unmatched short phrases without inline data, [Ensemble](Ensemble.java) tries six pairs of classifiers. One scores words and one scores character trigrams. Unknown features, blocked terms, small score margins or disagreement prevent a vote. Exactly one mode must propose an action. Accepting a suggestion only selects a command.
3. [Plan](Plan.java) validates the steps and shows their scope. The owner approves the read. Changed data or requests invalidate approval. Local Java code computes the answer. Quod checks structural rules, not what the owner meant.

The build trains 12 integer classifiers on 215 labeled examples using [train_ensemble.py](train_ensemble.py). [EvalExperts](tests/EvalExperts.java) runs spelling, ensemble, combined suggestions and the full console in that order. The last test starts without a mode, accepts a matching suggestion if needed, supplies synthetic data and checks the preview. On the [developer-written set](tests/ensemble_holdout.tsv), the console reached 24 correct previews, missed six and stopped all 30 unsupported phrases. Exact training phrases are excluded. This small text regression set does not measure real-world speech recognition or guarantee safety.

## Try the Tools screen

1. Under Numbers, enter 1 to 12 numbers with up to two decimal places separated by spaces or newlines. Try "add these up" or "find the average". Confirm the operation and item count. Try Minimum, Maximum, Median or Range on the same selection. Range is maximum minus minimum. Averages and even-length medians preserve exact fractions. For example, 7 and -2 have a median of 5/2 and a range of 9.
2. Under Numbers, use Import to choose a local document with the Android picker. Review the values and select a column to replace Numbers. Cancelling keeps the previous data. Import takes a copy. Reopen the file for fresher data.
3. Under Web enter link, button or other for each item. Under Phone enter on or off for each control. Try "link count" or "how many are off?".
4. Under Text, paste a note or import a UTF-8 TXT file. Try "count words" or "count nonblank lines". Review and approve the whole document. Words are whitespace-separated tokens including punctuation. Blank lines contain only whitespace. CR, LF, CRLF, NEL and Unicode line and paragraph separators break lines. The limit is 32,768 UTF-16 code units. A changed document needs fresh approval.
5. Type a nickname such as "morning check", tap Teach, select an operation and confirm. The device stores the normalized phrase and operation in private app preferences, separately per mode. The limit is 50 short phrases. Use only non-sensitive nicknames. Teaching never approves a calculation or updates model weights. Use Teach again to forget one or all phrases.
6. Share becomes available after approval. Review the exact plain text, then choose an app and recipient yourself. The receiving app can use the network. Editing the data or request clears the previous result.

On small screens scroll down for Import, Teach and Share. Inputs and results stay in memory and can reset on rotation or restart. The picker does not grant ongoing access. The keyboard and document provider have their own privacy policies.

## Combine actions and reuse a routine

Type **Sum, average and median** in Numbers or **Count words then extract dates** in Text. The request hint in each mode gives another example. Review the numbered plan and approve once. The planner supports two to four distinct reads of the same selection. If one clause is unknown, the whole plan stops. Literal Find searches, fixed reports and custom nicknames are standalone requests. Budget left and Budget used can pair with each other because both treat the first value as a limit.

Use **Save steps** before approval to keep one routine per mode. The app stores canonical commands only. After changing the input, tap **My routine**, then **Review**. Approval is always separate. **Forget** removes the saved routine. The Teach menu manages single-action nicknames separately.

**Voice** asks before starting local DarkDroid recognition. Use typing for sensitive requests. In Tools, dictation fills the request field and cannot approve it.

## Search a note, plan dates and check expenses

- **Text** accepts a literal search such as `Find: first` (up to 64 characters, ignoring case). Matching lines can include sensitive source text. Review before sharing. Duplicate lines lists each repeated nonblank line once after trimming outer ASCII spaces, with case preserved. Extract dates returns valid YYYY-MM-DD dates in order. Narrow the input if results exceed 20 entries or 1,200 UTF-16 units.
- **Time** takes two dates such as `2028-02-28 2028-03-13`. Days between and Weekdays exclude the deadline. Weekdays counts Monday through Friday including holidays. Due day names the deadline weekday. Weekly dates lists up to 20 dates at seven-day intervals from the start through the deadline. No calendar events or notifications are created.
- **Spend** takes up to 12 lines of pasted or imported UTF-8 TXT. Each line contains a date, signed amount with up to two decimal places and a category. Category totals groups labels ignoring case. Recurring flags equal positive amounts in the same category in adjacent months. A match is only a candidate. Use merchant-specific labels for fewer false matches.

```text
2026-11-04 12.50 Music
2026-12-04 12.50 Music
2026-12-05 23.40 Food
```

## Run a report

Each report shows a plan and requires one approval. Editing the input or request invalidates the previous result. Share opens a separate preview. Reports are fixed local operations with no background execution or saved report history.

1. Open Spend. Use the sample, paste dated rows, or choose TXT / CSV. CSV must have three columns in the order shown below. The header is optional. Use up to 12 entries in one currency.
2. Tap Budget report and enter 100, or type `Budget report 100`. The limit is supplied per request. Check the displayed month and expense count before approval.
3. The latest calendar month present in the selection determines category totals, net spending, percent used and balance. All selected months supply evidence of possible repeated charges. They are never added again to spending. The sample gives 35.90 spent, 64.10 remaining and a possible 12.50 music repeat. Use Spend report to omit the budget calculations.

```csv
date,amount,category
2026-11-04,12.50,Music
2026-12-04,12.50,Music
2026-12-05,23.40,Food
```

**Deadline brief** in Time combines the due weekday with elapsed days and Monday-to-Friday counts. **Text brief** combines word and line counts, dates and duplicate lines. Review excerpts before sharing. Both use the same limits as their individual operations.

[Report.java](Report.java) builds a fixed list of validated operations and checks the request and input again at approval. [ReportChecks.java](ReportChecks.java) checks deterministic reruns, stale approvals, month selection, refunds, overages and CSV validation. Quod constrains allowed operations and sizes. Java selects rows, computes amounts and builds the output.

## Local suggestions

Try typing `weekdys` in Time. For unrecognized wording, a nearest-neighbor model compares pairs of adjacent characters against the current mode's shortcuts and taught nicknames. It suggests the closest operation only when the similarity is at least 0.68 and beats the runner-up by 0.15. Tapping a suggestion fills the request for review. It never grants approval. Forgetting a phrase removes it from the model. This is local spelling assistance with a small vocabulary.

## Check a budget

In Numbers, enter `100.00 12.25 20.10 -2.35`. Choose **Budget left** for 70.00 or **Budget used** for 30.00%. The first entry is a positive spending limit. Enter up to 11 expenses after it, using negative entries for refunds. A negative balance means spending exceeded the limit. All values must use the same unit. The other six actions include every entry, including the first.

Numbers uses integer hundredths. Budget percentages round half up to two decimal places. Averages and medians that fall between hundredths are exact fractions of a whole unit. An imported column follows the same order and rules.

## File limits

- In Numbers, UTF-8 TXT with whitespace-separated numbers, UTF-8 CSV or tab-separated text, or an ordinary single-sheet XLSX workbook. PDF, Word and macro-enabled spreadsheets are unsupported.
- Tables have at most 32 columns and 12 data rows, optionally preceded by a simple text header row. Every offered column must contain only numbers without blanks. The app shows the parsed values before replacing anything. Each value must be within +/-178956970. Use a decimal point and at most two decimal places. Omit currency symbols, grouping separators and exponents.
- XLSX must be a contiguous rectangle starting at A1. Avoid merged cells, hidden rows, formulas, dates and number formatting. The parser reads raw stored values, without a spreadsheet calculation engine. Use trusted plain files only.
- Maximum file size 1 MiB. Text tables are capped at 32768 characters. Expanded workbook parts are bounded to 4 MiB total.

## How it works

[generate.py](generate.py) requires the checked-in trees to match retraining. It turns token splits into Java branches and enumerates Quod's generated predicate for the finite domain of full selections. The app checks a human-readable operation against the predicted label and a precomputed permission mask. The mask describes structural validity. User approval is separate. Java does the arithmetic locally. The four additional statistics and two budget operations use whole-request matching and [their own Quod rule](statistics.quod) for complete numeric selections. Text uses an explicit whole-request grammar. The build checks the Java bounds against the separate [document rule](document.quod) for both counts at every supported length and checks invalid operations at the boundaries. Quod does not prove the UI, classification or Java arithmetic.

## Build

Use a Linux build host with JDK 17, API 36 android.jar, D8 and apksigner from Android build tools 36.0.0, aapt2 on PATH and Quod 1.10.0. From the repository root, set ANDROID_JAR, D8_JAR and SIGNER_JAR to the respective files. Set POCKET_DEBUG_KEY to a private debug keystore outside the repo if rebuilding for an existing installation. The default debug key is generated under the ignored output folder. Do not use it for release signing.

```sh
quod build micro/policy.quod --output-file micro/policy.py
python3 -m micro.tree --check
sh micro/android/build.sh
python3 micro/android/tests/phrases.py
```

Run `python3 micro/android/tests/files.py` after the build with openpyxl installed to verify 11 generated XLSX fixtures. This compiles the test helper outside the APK.

For a local test alongside an existing install, set `POCKET_SIDE_BY_SIDE=1`.
This builds **DarkPocket** with the package ID `lab.pocket.local`.
It has separate storage, permissions and model imports. It cannot change the
speech behavior of a previously installed version. Keep the signing key outside
the repository to update the same local install later.

The script runs the Java engine checks, builds and verifies out/PocketLab.apk. Use the same signing key to update an existing debug installation. The signed binary and keystore are excluded from Git.

## Version 0.9 checks

The [4B routing trial](tests/ROUTING-4B.md) compares Qwen3.5-4B and Dory 2.0 on the Pixel. Both were tested separately from the APK. No model server or network permission is required to use Pocket Lab.

When the existing Numbers router abstains, a whole-request grammar checks common wording for totals, averages and extreme values. Try "Which amount is the smallest?" or "How much per row on average?". Unsupported qualifiers still require clarification. The [on-device check](pixel-v9.json) records which paths were tested.

## Version 0.8 checks

The [Pixel record](pixel-v8.json) includes two three-step approvals, saved routine recall after an update and removal. The built-in planner uses a small grammar, existing expert routes and validated per-step previews. It does not run a neural mixture-of-experts network.

The separate [model probe](tests/model_probe.sh) uses six synthetic prompts and never calls the app. Run `sh model_probe.sh model.gguf` from a phone shell in a directory containing a compatible llama-cli and local model. Use the same test with any candidate 4B GGUF. The tested 0.8B Q8 model returned two unwanted labels on requests to limit scope or forward a result. The app does not use it as a fallback. Six prompts can disqualify a candidate but cannot establish reliability.

## Version 0.7 checks

[Pixel 9 Pro results](pixel-v7.json) cover one approval per report on the built-in examples. Release to pre-draw took 13 to 35 ms. Import, typing, review and display refresh are outside this measurement. CSV parsing ran in the automated checks, and the phone UI tests used sample data.

## Version 0.6 checks

The [Pixel 9 Pro test record](pixel-v6.json) covers the nine new actions once each on sample data. Release to pre-draw took 20 ms median and 42 ms maximum. These samples do not establish worst-case latency for larger inputs or other devices. The [extra policy](extra.quod) constrains operation, mode and selection size. Java validates date and expense fields and binds approval to the original request and data.

## Version 0.5 checks

The [Pixel 9 Pro test record](pixel-v5.json) includes the two initial budget checks and 20 repeated approvals. The repeated taps took 15 ms median and 20 ms maximum from release to result pre-draw. The 200 ms target applies to in-app responses. This measurement excludes display scanout, typing, launch and file loading. It covers one device.

## Version 0.2 checks

The [v0.2 test record](pixel-v2.json) covers a physical Pixel 9 Pro and a two-core Android 9 emulator reporting 1.46 GiB usable memory. The emulator verified the small-screen picker, choice of a numeric workbook column, local phrase persistence and removal, and the result-only share preview. No message was sent. The emulator is a compatibility check, not a physical low-end phone benchmark. On the Pixel, the median of 11 approval releases to pre-draw was 16 ms. The separate read engine measured 24.5 microseconds median. These times exclude user review.

## Original version 0.1 measurements

[Recorded run](pixel.json) on one Pixel 9 Pro, Android API 37. The installed package matched the signed binary by SHA-256. All six example results were checked on screen. App launch used am start -W. The 20 approval samples use Android input taps from ADB and measure ACTION_UP event time to the first pre-draw callback. Median 15 ms, range 10 to 20 ms. This does not include display scanout, the initial shortcut tap or user review time. Fourteen taps alternated the two Web tasks. One cold launch took 485 ms. No user input values are logged by the timer.

The separate engine test ran the installed DEX with app_process, after 600 warmups. It checks validation, preview, approval and computation, with no UI. It also tests mismatched data, unsupported instructions and all finite policy combinations including adjacent invalid sizes. Two dumpsys meminfo samples of the foreground application showed about 118 to 121 MiB PSS, including Android runtime and rendering. These results do not predict budget-device performance.

```sh
adb shell 'p=$(pm path lab.pocket | cut -d: -f2); CLASSPATH=$p app_process /system/bin lab.pocket.Bench'
```
