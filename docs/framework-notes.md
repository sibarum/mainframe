# Framework notes

Findings about VexelRay, vexelray-gui, Kronometer, tactroller and atchung that came out of building
**MainFrame** — things the framework does not have, does not document, or does in a way that cost time to
discover.

**Why this file exists.** An application built on a framework is the only place its gaps are visible, and they
are visible exactly once: at the moment they are worked around. A workaround with no note beside it becomes a
piece of application code nobody can tell from a design decision, and the framework never hears about it. So
the rule is to write the note *when the workaround is written*, not in a retrospective, and to write down what
was measured rather than what was assumed.

**Before writing a workaround, ask whether it is a component.** If the answer is "every project on this
framework will write these same four calls" — that is a finding, and the fix belongs upstream. Say so here
with that framing, so the [retrospective](retrospective.md) at the end of the milestone has a candidate rather than a
complaint.

## How to write one

    ## FN-1 · One line saying what is missing 🔬
    
    What was wanted, what the framework offers instead, and what was done about it.
    Then: what it costs, and what the framework could do about it.

The markers are a filter, not decoration:

| | |
| --- | --- |
| 🔬 | a framework gap — something upstream could fix |
| 💡 | an idea, not yet a finding |
| 📋 | carried over: needs re-verifying against a newer build before it is repeated |

## Findings

The numbers start again at FN-1 for the 0.2 rebuild; 0.1's notes are in `GitHub/mainframe`'s history.

## FN-1 · An application with a grammar of its own still has nowhere to put its parse 🔬

0.1's FN-1, met again on 0.2 (M0). `mainframe --dir=a --dir=b pwsh -NoProfile` is out of `Launch`'s reach: it
refuses `-NoProfile` as an unknown option, keeps one value per key so the second `--dir` replaces the first, and
reads a bare number in the command line (`python 3.py`) as a frame count. So `MainFrame.main` takes its own part out
with `Command.parse` and hands the framework the rest, as 0.1 did, and the parse reaches the wiring only through a
static (`Command.launched()`), set by `main` and read by the `ReadStartup` job. A step could not read it; a recipe
cannot be handed it.

**For the framework:** a way to give `VexelApplication.run` a value the wiring can provide (`run(wiring, args,
extras)`), or `@VexelApp(arguments = MyGrammar.class)` naming a parser the generated `main` calls, whose result is a
provided part; and its option names in the usage line.

Checked live in M1: `mainframe --bogus` stops before a window opens, exit 2, but with the framework's message. It
lists the framework's options only and gives the usage as `mainframe [--key=value] [frames]`, so someone who mistyped
`--dirs` is told neither that it exists nor that a command line may follow.

## FN-2 · A widget's messages are keyed by its window, not by the widget 🔬

`TerminalScreen` publishes `SENT` and `FITTED` on topics built by `Addressed.edge`/`Addressed.state`, whose key is the
window (`tree(address)`). Each tab's `Shell` is a destination keyed by the tab, so it cannot hear a screen's
messages as they are: they would all go to one key. The view keeps a map from each screen's address to its tab and
sends each on as `Typed` or `Resized` with the tab's id: two forwarding methods, and a hop on the GUI thread per
keystroke. Any application that gives each pane or tab a connection of its own meets this.

**For the framework (vexelray-gui):** let a part keyed per widget hear a widget's topic by the widget's address (a
topic keyed by `address()` as well as scoped by window), or say in `Addressed` that per-widget hearing is the
view's to forward and why.

## FN-3 · A source's `open` has no door for a failure it expects 🔬

What escapes a destination's `open` halts the application, and a command line naming no program
(`mainframe nosuch.exe`) is the person's typo. `open` cannot return "no connection, and why", so `Shell`'s connection
is a `Session(Pty pty, String problem)` that may hold nothing, `open` catches what starting throws, and `run` answers
at once with a `ShellEnded` carrying the reason. Every `write` and `close` checks for the empty session.

**For the framework:** an `open` that may return a refusal (an `Opened<C>` of a connection or a reason), which the
framework turns into the run's reply without calling `run`, `write` or `close`.

## FN-4 · A source's sender cannot be a lambda in a test 🔬

Vexplore's FN-16, met by `ShellTest`: `Sender` is not a functional interface, so collecting what `Shell` reads is a
bus, a tick, an inbox subscribed before the run, `Sender.outside(bus, topic, Cause.source(...))`, and running the
tick while waiting.

**For the framework (atchung):** `Sender.of(Consumer)`, delivering at once with no bus.

## FN-5 · A terminal's text is not readable by a script, so nothing can wait for a prompt 🔬

`ottermate` waits with `await <landmark> <text>`, which reads a node's accessible name. A `TerminalScreen`'s is
empty, so a script cannot wait for the shell's first prompt or a command's output, and `settle` does not wait for a
program. M0's check drove a background run with separate `ottermate` calls, letting the time between them be the
wait. 0.1's README had the same gap ("give it one before typing").

**For vex-suite-common (the tty widget):** the screen's visible text, or its last lines, as its accessible name or
a readout a script can `await`.

## FN-6 · The title bar's lockup names the `-gui` module, not the application 🔬

Seen in M0: under `exec:exec` the lockup reads "mainframe-gui", the `-gui` module's `<name>`, not "MainFrame". The
lockup is `About.name(info, build)`, which prefers the build's name to the `@VexelApp` title, and the template's
two-module split makes the build the `-gui` module's. Every application generated from it shows its module's name
unless it renames its pom. Not traced further.

**For the framework (template):** name the `-gui` module's build after the application, or have the lockup prefer
the title.

## FN-7 · No key button in the title bar 💡

In M0's runs the title bar showed the screenshot and automation instruments and no key button, though the view
declares eight actions on the key map and the framework says it places one on every bar. Seen in `ottermate tree`;
not looked into, so this may be a condition of the button's not yet understood here.

**Resolved, not a gap** (read in the source while drafting docs/passthrough.md, M2): the framework adds the key
bindings as a line, *Key bindings…*, in the app menu the lockup opens, once any action is declared
(`VexelApplication`, `KeymapWindow.instrument`). It has no badge, so by design it never stands on the bar. Not yet
seen live.


## FN-8 · A widget's per-character edge fills a view's mailbox sized for 64 🔬

`TerminalScreen` publishes `SENT` once per character typed, all in the frame the keys arrive in, and the view
hears them in its next frame. An `@Subscribe` mailbox holds 64 edges and one more halts the application (T4.2), so
the first `ottermate type` of a 150-character line stopped MainFrame with *mailbox for topic ...TerminalScreen.Sent is
full at capacity 64*. A person never types 64 keys in a frame; a script, a paste-as-keys tool or a long-stalled
frame can. Done: `@Subscribe(capacity = 1024)` on the view's `sent`, which moves the cliff rather than removing it.

**For the framework:** an edge produced and consumed on the GUI thread can be bounded by what one frame produces.
Either a widget sends a frame's typing as one message (the screen batching its `SENT`s, as it could at the end of
the frame body), or a view's mailbox for a topic published on its own thread is drained in the same frame. A
capacity is a guess at the traffic; neither of these needs one.

## FN-9 · A source that outruns a view halts the application 🔬

The measurement M1 asked for, `type` of an 8 MB file in a tab, never got as far as the draw. `Shell` reads the
pseudo-terminal 16 KB at a time and sends each read as an `Output`. It reads faster than the view hears, so about
250 ms in the view's `Output` mailbox was full at 64 and the bus halted MainFrame (*full at capacity 64 after 69
delivered*). Any program that writes fast enough does it: a build log, `cat` of a large file, `git log -p`.

The framework's ruling (components.md §11, question 1: "Backpressure: nothing in the framework") puts this on the
source: one that can outrun its hearers buffers and batches. Batching by time alone keeps the cliff, since a view that
takes longer to draw a big batch lets the next ones pile up. What bounds it is the source sending only when the
view has taken what it sent. That is flow control written by every application with a fast source, through a
message of its own. **Built in M1** (rebuild.md's M1 has it and the measurement): `Shown(id)` from the view per
`Output` fed, and `Shell` holding two in flight per tab, buffering the rest as one, and stopping reading at 1 MB
waiting. About 70 lines, a record and a test, which every fast reader on 0.2 would write again.

**For the framework:** a source's `Sender` that is told when its hearers have room, or a "latest unconsumed batch"
topic kind whose publisher appends to what has not been taken yet, would make every fast reader (a terminal, a log
tail, the Inspector's link) correct without a protocol of its own.

**Answered 2026-11-15, half of it** (vexelray-framework components.md section 15): a source's send now waits while
a hearer's mailbox is full, so a fast program can no longer halt MainFrame, with or without `Pace`. `Pace` and `Shown`
stay, for the other half: they merge what arrives while the view draws, and the screen redraws once per feed, so
without them `type` of 8 MB would be about 100,000 one-line feeds. They go when a widget can draw once per frame.

## FN-10 · `Tabs` has no place for an application's own nodes, beside the headers or over one 🔬

M2 wanted a + after the last header, the passthrough pill at the bar's end (docs/passthrough.md), and a rename field
standing in for the header it renames, as 0.1 had all three. `Tabs.bar()` may not be given children ("a stranger
among them puts every index one out"), `strip()` is to style and not restructure, and a header is the skin's. So the
+, the pill and the rename field float in a box round the tabs, pushed to its right edge by a float at x = 10,000 rem
that the parent clamps. The + no longer follows the last header, and the rename field is at the bar's end rather
than over the header. Placing a node over a header by its rect needs the dpi, which only the widget library's
`Seams` gives.

**For the framework:** a trailing slot in the tab bar (`Tabs.trailing(Node...)`), laid out after the headers and
outside their index; and an in-place header edit (`Tabs.rename(index)` publishing what was typed), which every
tabbed application with names wants.

## FN-11 · A double-click on a header is not a message a view can declare 🔬

Renaming a tab by double-clicking its header needs to hear that double-click. `Tabs` publishes `SELECTED` and
`CHOSEN`, not a header's double-click; the tree's clicks are a per-tree topic (`gui.clicks()`, with `clicks()` 2 for
a double), which a `@Subscribe` cannot name since it is not a payload's static `TOPIC`. So the view opens
`gui.mailbox(gui.clicks(), ...)` in its constructor and matches the click's node to a header: drained in the frame
like its other mailboxes, but a mailbox the processor does not see.

**For the framework:** `Tabs.ACTIVATED` (a header double-clicked or Entered), as `ListView` has for a row.

## FN-12 · A menu line cannot show its chord 💡

The Terminal menu's lines send what the key map's chords send, and a menu bar shows the chord beside each line so a
person learns it there. `Menu.Builder.item` takes a label, an icon and a message; nothing for a shortcut. 0.1 had no
menus, so this was not missed then. **For the framework:** an item that names the key-map action it stands for, its
chord read from the key map as the person has it, so a rebinding shows in the menu.

**Fixed upstream** (vexelray-gui `073cde9d`, adopted 2026-11-10): `Menu.Builder.command(id)` names the key-map action a
line stands for, and the line says that action's first chord as the key map has it now. Every Terminal menu line that
has a chord names its action.

## FN-13 · The framework's key-bindings window cannot be opened by a `WindowCommand` 🔬

M3 meant to put *Key bindings…* in the Terminal menu beside *Settings…*, since an application's menu is where a
person looks for its commands. A menu line sends a message, and a window is opened by `WindowCommand.show(key)`.
But `Windows.command` finds only the windows declared through `Windows.named`, and `KeymapWindow` registers itself
through `GuiApp.window`, so `show("keymap")` is logged as "no window has that key" and ignored. The line was left
out; the app menu's *Key bindings…*, which the framework adds itself, works.

**For the framework:** declare the key-bindings window through `Windows` like any other, so a `WindowCommand` (from a
menu, a chord, a script) can open it by its key.

## FN-14 · A key-map action can only be declared application-wide, then moved 🔬

The Open dialog (M4.2) wanted Esc on its list, scoped to it, as the rename field (M2) wanted Esc on its field. An
action is born application-wide (`Keymap.action`) and moved with `within`, and the key map refuses two actions that
default to one chord in one place, checked at the declaration. The terminal's Esc is application-wide until the first
tab comes to the front, so whichever of two views declares its Esc second fails, and the order views are built in is
the wiring's, not the application's. Both scoped Escs are declared first in the main view's constructor, and the
dialog's is sent to the dialog's view as a message (`OpenPage.Key`).

**For the framework:** `keys.action(id, label, chords).in(gui, node, scope)`, declaring an action straight into its
place so the refusal is checked there; or the shared-default check done when the chords are claimed, not when the
action is named.

## FN-15 · A headless tree runs the real jobs against the real home 🔬

`VexelApplication.tree` builds the application without a window, and `ViewTest` drives it by message, which is what
makes the view testable at all. But the tree runs the real components and the real jobs, with the framework's
`Settings` on the person's own home. From M3 on, a test's `ChangePrefs` reached the frame, which saved it: the real
`~/.mainframe/settings.properties` (shared with a 0.1 MainFrame) was overwritten with a test's text size and motion,
and the keys a 0.1 MainFrame had for its shell, folder and launch workspace were removed. In M4.2 a test's
`OpenWorkspace("night", false)` reached the real `LaunchWindow`, which started a real MainFrame on the real home.
Found when the build hung on that child's inherited output.

Done: the parent pom's surefire gives every test JVM a home of its own (`user.home` = `target/test-home`) and
`mainframe.launch=off`, which `SelfLaunch` honours; `ViewTest` refuses to build its tree without both. A switch in
production code for a test is the cost.

**For the framework:** a tree for tests that runs on a home of its own by default, and a way to stand a job in for
a test (`VexelApplication.tree(wiring, args, Jobs.answering(...))`), so a view test hears what the view sent without
the frame and the jobs acting on it.

## FN-16 · A Board card has no place for a field, and no key of its own 🔬

The Workspaces window (M4.3) shows a workspace's folders as cards on a `Board`, and the design (docs/workspaces-page.md)
renames a card's tab in place: its name becomes a field, Enter keeps it, Escape gives it back; and Delete removes the
selected card. A card is a node the application's face builds once, and the board owns where it is, so a field in it
would be one more widget per card, named per card, made and dropped as cards come and go; and a key for a card cannot
be declared, since a keymap action is born application-wide (FN-14) and a `FOCUSED` claim needs the node that holds
focus, which is whichever card the board focused.

Done: one rename field under the cards ("Rename front to [ ]"), as the tab bar's is beside its headers (FN-10), opened
from the card's menu; Remove only from the menu, not by Delete. What the framework could do: a card face that can
hold an in-place editor (a `Face` with an editing state, as a list row's would want too), and a deck-level action that
reaches the focused card's item, as `ListView.action` does for a row.

## FN-17 · A list says back a selection the application made as if the person had made it 🔬

`ListView.selection().at(row)` selects a row, and the list then publishes `SELECTED`, a frame or more later, exactly
as for a click. The Workspaces view selects the row the component says is shown, and tells the component when the
person picks another. With the echo arriving late, it read as the person picking the old row: the component had moved
on to a workspace just made, and the echo selected the one before it again. Seen live in the first run of M4.3.

Done: the view keeps the selections it made and drops each when the list says it back (`WorkspacesView.echoes`). What
the framework could do: say who selected (`Selected.byPerson`), or not publish for a selection set in code, as
`TextField.text` makes no undo entry.

## FN-18 · A field put away keeps its typing in the window's history, and undo stops there 🔬

A `TextField` records its typing in the history bound above it: in a framework application, the window's. The
Workspaces window records its steps there too (Vexplore's `Journaled`), and a card's rename field is shown, typed in
and put away. The next Ctrl+Z undid the rename; the one after reached the typing, whose field was hidden, and was
refused (`Gui.undo` refuses an entry whose target has left the tree). Every step behind it was out of reach. Seen live:
two Ctrl+Z, one undo.

Done: both of the window's fields keep their own history (`TextField.history(new History())`), so inside a field Ctrl+Z
undoes its typing and outside the window's steps. What the framework could do: drop, or step past, an entry whose
target is hidden for good; or say in `TextField`'s javadoc that a field shown for a moment wants its own history, as it
says a document does.

## FN-19 · ottermate cannot answer a folder picker 🔬

`PickFile` opens the platform's dialog, and a live check driving the app by `ottermate` has no verb for it, so *Add
folder…* and *Change folder…* (and Settings' *Choose…*, and Ctrl+O's *Open folder…*) are checked only in `ViewTest`,
by publishing `Picked`. The live check of M4.3 used folders a workspace already had. What the framework could do: let
an automation run answer `PickFile` itself (`ottermate pick <path>`), as `Dialogs` can be replaced in a test.

## FN-20 · A text field's larger text loses its descenders 🔬

The Workspaces window's name is a heading that is a field: a `TextField` with `textSize(1.5rem)`. Its "y" and "g"
were cut at the baseline ("day" read "dav"), with the field's default height or one of 2.75rem. At 1.25rem they are
whole. Done: 1.25rem. What the framework could do: size the field's line from its text size, or clip at the node
rather than at the line.

## FN-21 · A terminal cannot say its program is waiting for input 🔬

`--insert-path` types a file's name on the first tab's input line once its prompt is drawn, and only then (M4.4).
`TerminalScreen` says what the program wrote, its title and its size, but not that the program is now waiting for
input, so "the prompt is drawn" is 0.1's guess: it has written, then been quiet for 300 ms. On 0.2 that guess needs a
clock, which a step may not read, so the view keeps it with the framework's `Timer` (a beat after each output, counted
only if none came since). It worked live; a slow prompt that pauses mid-draw, or a shell writing a banner in two
bursts more than 300 ms apart, would get the text early. What vex-suite-common could do: shell integration's marks
(OSC 133's "prompt start"/"command start", which PowerShell, bash and zsh can be set to send) parsed by `Terminal`
and said as `TerminalScreen.PROMPTED`, with the quiet guess only where no mark ever comes.

## FN-22 · The Windows pseudoconsole carries no native-image metadata 🔬 (fixed upstream)

A native MainFrame stopped as its first tab opened: `MissingForeignRegistrationError` for `CreatePipe`'s downcall,
raised in `Shell`'s `open`, which halted the application (a failure `open` did not declare, FN-3). The JVM run needs no
registration, so nothing before M5 could see it. `vex-suite-common-pty-linux` ships its own `reachability-metadata.json`
with its downcalls; `vex-suite-common-pty-windows` ships none, for `ConPty`'s fifteen kernel32 calls and
`GetShortPathNameW`. The error's suggested entry was blank, and the tracing agent records every downcall in the process
with no name, the window system's included, so the signatures were read from `ConPty`'s `FunctionDescriptor`s.

Done: the eleven distinct signatures are in MainFrame's own metadata, with a note saying whose they are. What the
stack could do: `vex-suite-common-pty-windows` carrying them, as the Linux module does, so every application with a
terminal gets them; and a test in that module that builds a native image of a tiny program opening a pseudoconsole,
since only a native run can miss them.

Resolved upstream, 2026-11-21: `vex-suite-common-pty-windows` lists every downcall `ConPty` and `WindowsPtyPlatform`
bind in its own `reachability-metadata.json` (since vex-suite-common `cc341a7`), the same eleven signatures MainFrame
carried, and its own `native-image.properties` carries the FFM flags (`a6a4c6e`). So MainFrame's copy is deleted, with
the rest of its metadata (the `java` launcher's JNI calls and the JDK's locale data, which a JVM trace records and a
native image does not need), and the pom imports `vexelray-bom` instead of naming versions. The reason it belongs
there: a jar's metadata travels with the jar, so every application with a terminal inherits it and none copies it.
Verified: a native `mainframe-debug.exe` built with no metadata of its own opened its first tab's PowerShell and ran
`echo` in it under ottermate, with no registration error in its log. Not verified: the other shells, and Linux.

## FN-23 · A script cannot wait for a tab, or find one 🔬

The kept check of the main path (M5, `checks/main-path.txt`) opens a tab, renames it, and opens a workspace's two tabs.
`await <landmark> <text>` reads a landmark's name, and the tab bar's (`tabs`) is blank: its headers are not part of
it. `find <text>` did not match a header named `check-home` that `tree` showed, and it answers `ok (nothing
matches …)` when nothing does, so it cannot stand in as an assertion either. Done: those steps are photographed, not
awaited; the check asserts what the Workspaces and Settings windows name, and the runner reads the workspace files
afterwards. What the framework could do: the tab bar named by its headers (as a box is named by its texts), or each
header a landmark of its own; and `find` answering `err` when nothing matches, or an `expect` that does.

## FN-24 · A script cannot wait for a window to open 🔬

Ctrl+O's dialog opens when a job has listed the workspaces, so `window open` straight after the key answers `no
window 'open'`, and two `settle`s do not cover the job. The guide says a target may name its window (`await
open/open.list`) and act there from any window; the running application refused it: *'settings/settings.dir' is in
window 'settings', and this driver is window 'main'*. That was with the stack as installed on 2026-11-07, whose
startup warns that its pieces were built against different commits, so the guide and the server may simply disagree
by version. Done: `stream gpu for 1500` before each `window` that a job opens, as a bounded wait, which is a
workaround and reads as one. What the framework could do: `await window <name>`, bounded like `await`; and the
cross-window target the guide describes.

## FN-25 · Nothing says how to try the installer locally 🔬

Building and running MainFrame's installer on this computer, without publishing, took reading three repositories:
`installer.json` names no tool; the `installer-core` CLI jar is what reads it (`vexelray-installer`'s README); a local
install needs `--base-url` and `--asset-base-url` at `127.0.0.1`, the assets copied to `releases/<tag>/` and
`serve.ps1` serving the folder (`vexelray-dist/deploy.ps1 -Local`, which builds the whole suite from the GitHub
checkouts, not one app from here); and a snapshot already installed under the same version needs `-Force`. A comment
in `installer.json` would have pointed the way, but the config is read with `FAIL_ON_UNKNOWN_PROPERTIES`, so a
`"comment"` key fails generation, and the template makes no `installer.json` at all (`getting-started.md` says to carry
it over). Done: those steps by hand, into the scratchpad, on port 8417. What the framework could do: `installer-core`
taking a `"comment"` key and the template writing an `installer.json` with one; or one command, `--local`, that
generates, stages and serves an app's installer for a try on this computer.

## FN-26 · The build bill never finds an application's own installer.json 🔬

The title bar said `mainframe-gui`, in every window and the framework's dialogs. The framework names a bar
`About.name`: the bill's name, which `vexelray-build`'s `identify` takes from `installer.json`, else the pom's
`<name>`. It looks for `installer.json` beside the module's pom (`vexelray.installer.config`), and a generated
application keeps it at the repository's root, beside the parent pom, so the bill never reads it: the name falls to
the gui module's `<name>`, and the app id stays `<groupId>.<artifactId>` (`dev.mainframe.mainframe-gui`), not the
`appId` the installer's Linux desktop entry declares (`dev.mainframe.mainframe`), so on Linux the dock would not match
the windows to their icon, and the check that says so never runs. Vexplore's bar says `vexplore-gui` for the same
reason; Rasterware's says its name because its pom says `<name>Rasterware</name>`. Done: the gui module's `<name>` is
`MainFrame`, as Rasterware's is, which fixes the bar and leaves the app id as it was. What the framework could do:
look for `installer.json` up to the repository's root, or have the template set `vexelray.installer.config` to the
root's; then a mismatched app id fails the build, as it is meant to.

## FN-27 · A bar's title is drawn in the menus' shade, and an app cannot change it 🔬

The main bar read *MAINFRAME · Terminal · MainFrame*: the title the framework gives every bar (`@VexelApp`'s
`title`) sits right after the application's menus, in the same `Role.DIM` and the same size as their labels, so it
reads as one more menu. The author clicked it, and nothing happened. `TitleBar` keeps its title node private and
takes only `title(String)`, so an application can say what the title is but not how it looks. Done: the main bar's
title is blank (`titleBar.title("")`); the OS's window title is still the app's. What is wanted next is the open
workspace's name there, in a shade that is plainly not a menu, which MainFrame cannot draw. What the framework could
do: set the title apart from the menus by default (a fainter role, or a divider between them), or let an application
style it.

## FN-28 · A wordmark is told about the pointer, never that its menu is open 🔬

The author wanted the wordmark to glow in its own greens under the pointer and to turn the accent only once the app
menu is open, as a menu bar's open menu stays lit. `TitleBar.Wordmark.ink(Paint)` is handed `Role.INK` at rest and
`Paint.of(Role.ACCENT, state)` while hovered or pressed (`paintLockup`), and nothing when the lockup's menu opens or
closes: the bar knows (`appMenu` opens it through `Seams.openMenu`) but keeps it to itself, and once the pointer moves
into the menu the lockup is back to `NORMAL`. Done: MainFrame tells the hover paint apart (`ink.equals(Paint.of(
ACCENT, HOVER))`) and glows its greens there, keeping the accent for the press, so the accent shows only while the
button is down. What the framework could do: keep the lockup lit while its menu is open (its plate too, as a menu
bar's open menu is) and say so to the wordmark, an `open` state or a separate call beside `ink`, so a logo can choose
its own look for hover, press and open.

**Fixed upstream the same day** (vexelray-gui `v0.2`): `ContextMenu` tells whoever opened it when it closes, the
lockup and the bar's menus stay lit while theirs is open, and `Wordmark.state(pointer, open)` says both (its default
inks as before, and the accent while open). MainFrame's wordmark now overrides `state`, so the workaround is gone.

## FN-29 · A terminal's ANSI palette is fixed, and baked into what it has already drawn 🔬

The light look wanted the terminal to follow it: its default ground and text, and the sixteen ANSI colours a program
names. `TerminalScreen.colors(bg, fg)` takes the defaults, as colours rather than roles, so the view hands it
`Look.TERMINAL_PAGE` and `Look.TERMINAL_INK` again on each `ThemeShifted`, and that much follows the look (conhost
sends Gray-on-Black, the console's own default, as the terminal's default, so most shell output follows too). The
ANSI palette does not: `Terminal.Palette` is a static Campbell table (vex-suite-common), and a cell keeps the RGB the
palette gave it when it was written, not the index. On the light page Campbell's Yellow (`#F9F1A5`), White and Cyan
nearly vanish, and PSReadLine writes every command name in Yellow, so the line being typed is hard to read. Done:
nothing beyond the defaults; the dark look is Campbell as before. What the framework could do: keep a cell's colour
as a palette index (or the default) until it is drawn, and take the sixteen as a palette the screen is handed, ideally
as roles, so an application gives its light look a light ANSI set (One Half Light's, say) and what is already on
screen recolours with the rest. The selection's fixed `#A0264F78` would want the same.

**Fixed upstream** (vex-suite-common, adopted 2026-11-13): a cell keeps the colour a program named (the default, a
palette number, or a 24-bit colour marked as one), and `TerminalScreen.colors(TerminalColors)` takes the sixteen, the
ground, the default text and the selection as paints, resolved each frame and faded with the tree.
`TerminalColors.following(CAMPBELL, LIGHT)` answers per look; `Look.TERMINAL` is that with MainFrame's own ground and
ink, handed once to each screen, and the `ThemeShifted` handler is gone. The light set is the stack's, each colour held
to 4.5:1 on the light ground in `LookTest`; the dark look is Campbell, unchanged.

## FN-30 · A headless frame never ticks the clock, so nothing shown or hidden finishes arriving or leaving 🔬

The action bar (docs/action-bar.md) is the root column's last row, hidden until shown, under a box sized `grow(1)`
that holds the tabs. In the real window, showing it shrinks the box and the terminal in it re-fits, and hiding it gives
the rows back (seen with `ottermate`, 2026-11-21). In the tree `VexelApplication.tree` builds for a test, the bar is
laid out at the window's foot (its field at y≈650 of 720) but the terminal above keeps its whole height (68 to 720) and
never says a new size, however many frames are run; and a hidden bar's field is still laid out frames later.

The likely cause: `VexelApplication.frame` runs the logic and `Seams.frame`, but not the clock's tick that the real
loop runs (`FrameStage.CLOCK`, `krono::tick`), so an arrival or a departure, which the framework fades for every node
shown or hidden, never ends. Not proved beyond that reading and the two symptoms. So `ViewTest` checks only that the
shown bar is laid out inside the window and that the view follows the setting; the re-fit is the `ottermate` check's.

What the framework could do: tick the clock in a headless frame (by a fixed step, so a test is repeatable), or give
`Frames` a way to run motion to its end. Every application with something shown and hidden next to a widget that
measures itself will want to test it.

## FN-31 · An application cannot add an effect to the canvas shader, so an icon's outline is never drawn 🔬

The action bar's macros (docs/action-bar.md) offer five effects on a button's icon: plain, glow, shadow, outline and
bold, `IconView`'s `glow`, `shadow`, `outline` and `weight`. The last two are shader effects, drawn only where the canvas
shader was composed with `Effects.WEIGHT` and `Effects.OUTLINE`. `FrameworkShader` composes `WEIGHT` (the theme thickens
an `IconButton`'s icon under the pointer) but not `OUTLINE`, and its javadoc says "an effect only the application draws
is the application's to compose"; but `VexelApplication` builds the shader with `FrameworkShader.of(fonts)`, and nothing
in `Appearance`, a recipe or the wiring lets an application name an effect of its own.

So a macro whose file says `outline` is kept as it says and drawn plain (`MacroLook`), until the framework has a way.
What it could do: a list of extra shadelets on `Appearance` (or a recipe the wiring reads), composed into the shader
the application draws with, and baked at build time as `FrameworkShader` is.

## FN-32 · Nothing outside the key map hears a rebind, so a control that shows a chord can go stale 🔬

The action bar's Send says the chord that sends from its field (Ctrl+Enter until the person changes it), so the button
and the key map never disagree. `Keymap.chords(action)` says the chords now, and `Trigger.text()` spells one as the
key-bindings window does, but nothing says when they change: `KeymapEditor` re-renders on `overrides().onCommitLatest`,
and `overrides()` is package-private. The person's own chords are also read only after the tree is built
(`VexelApplication`, `keymap.persist`), so a view that reads them while building sees the defaults.

So `View.showSendChord` asks again at the moments the label matters: when the view is built (the default), when the
action bar is shown, and whenever its field takes the keyboard, which is where a rebound Send is next used. Its cost: a
chord rebound while the bar is on screen and the field already has the keyboard shows the old chord until the field
takes the keyboard again. `chords()` builds the effective map each time, so it cannot simply be asked every frame.
What the framework could do: the key map's chords as state an application can hear (`Keymap.onChange`, or a message on
the bus per rebind), or a `Button.shows(Action)` that keeps a label equal to an action's chord, as a menu item's
`.command(id)` already shows its chord when the menu opens.

## FN-33 · The terminal's faces lack the symbols CLIs print, so Claude Code draws missing-glyph boxes 🔬

Claude Code in a MainFrame tab shows the missing-glyph box where it prints its message bullet `⏺` (U+23FA), the result
indent `⎿` (U+23BF), its thinking spinner `✻ ✳ ✢ ✽`, the prompt `❯` (U+276F), the mode line's `⏵⏵` and `⏸`, and
`✓ ✔ ✗ ⚠ ↯`. The view lays the terminals out with `fonts.layout(fonts.face("mono"))`, whose chain is Noto Sans Mono
then Noto Sans (`TextFaces.standard()`, `withFallback("sans", "mono")`); measured against the baked atlases, neither
face maps any of those code points. Noto Sans Mono has all of Box Drawing, Block Elements and Geometric Shapes, but
118 of 256 Miscellaneous Technical, 4 of 192 Dingbats, 3 of 256 Miscellaneous Symbols, 23 of 112 Arrows and none of
Braille (the spinner most other CLIs use). Noto Sans adds none of them.

Nothing was done here: the chain is the stack's, and the fix is a font. It is the gap vexelray-gui's
`docs/reference/theming.md` §6 already names ("a face that covers them … dropped into `vexelray-text/fonts` as a third
family and added to the standard fallback"), met now in the application where it shows most. What the framework could
do: bake Noto Sans Symbols 2 (Dingbats, Misc Symbols, Misc Technical, Braille, the arrows) and Noto Sans Math
(`∗`, the rest of U+2200–22FF) as families in `vexelray-text`, and put them after `mono` in `TextFaces.standard()`'s
fallback. A symbol from a proportional face then needs centring in the terminal's cell, which `TerminalScreen` should
do for any glyph not from the cell's own face.

## FN-34 · The BOM can pin an older library than the stack is built against, and nothing says so 🔬

Met on 2026-12-23, building with the latest of everything. `vexelray` builds against supirvast 0.2.5-SNAPSHOT
(`40175f0`), but `vexelray-bom` still said 0.2.4-SNAPSHOT, and `vexelray-gui`, `dxgi-bridge` and `vex-suite-common` pinned
0.2.4 too. The BOM manages the transitive edges, so an application gets 0.2.4 under a `vexelray-shader` compiled
against 0.2.5, with no warning from Maven. No failure was seen: the mismatch was found by reading the pins.

Every build here was given `-Dsupirvast.version=0.2.5-SNAPSHOT`, which Maven applies to an imported BOM as well, and
nothing in this project's pom changed. The pins in those four repositories were then moved to 0.2.5-SNAPSHOT the same
day, so a plain build gets it too. What is still missing is anything that would have said so.

The same run found most of `~/.m2` behind the sibling checkouts, which Maven cannot see either: a snapshot's version is
the same on every commit. The stamps `vexelray-build` puts in each jar already hold what is needed, so a goal of that
plugin could compare each part's commit with its checkout's `HEAD`, and its version with the BOM's, and say what is
behind. `vexelray-fields`, `vexelray-codec-record`, `ffmpeg-wrapper`, `vex-suite-common` and elektroq carry no stamp
in their jars, so it would need them stamped first.
