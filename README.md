# MainFrame

A terminal window that wraps the native OS shell. It is a real terminal emulator, not a shell of its own: PowerShell
runs unmodified inside a Windows pseudoconsole (ConPTY), and MainFrame draws what it writes and sends it your keys.

This is MainFrame 0.2: everything 0.1 did, rebuilt on VexelRay 0.2 ([docs/rebuild.md](docs/rebuild.md) has how, milestone by
milestone). Tabs of shells, their settings, and workspaces: saved sets of folders with environment scripts, opened at
launch or with Ctrl+O, and edited in a window of their own with undo for every change. The Workspaces window was
redesigned rather than ported ([docs/workspaces-page.md](docs/workspaces-page.md)). New since 0.1, an action bar under
the tabs ([docs/action-bar.md](docs/action-bar.md)): a field whose text Send runs in the tab in front, and where
MainFrame's own chords work, so the terminal has every other key.

## Run it

From this folder, the parent of the two modules:

```
mvn install -DskipTests
mvn exec:exec -pl mainframe-gui
```

`exec:exec` rather than `exec:java`, so native access can be enabled for the pseudoconsole's foreign calls. The tab
starts where MainFrame was started (under Maven, `mainframe-gui`), running this platform's first shell: Windows
PowerShell on Windows. A command line after MainFrame's own options runs instead of the shell:

```
mvn exec:exec -pl mainframe-gui "-Dapp.args=cmd.exe"
mvn exec:exec -pl mainframe-gui -Dautomation=0         # a driving socket on a free port (see Automation)
mvn test                                               # the frame, the shell on a real pseudo-terminal, the tree headless
```

When the shell exits, its tab closes, and with the last tab the window. A command line that will not start keeps its
tab open and says why in it.

### Checking the main path

`checks/main-path.cmd` (or `checks/main-path.sh` from Git Bash or on Linux) drives the main path with `ottermate`, on
a home of the run's own under `mainframe-gui/target/check-home`, never your `~/.mainframe`. It launches MainFrame and
then:
- opens a tab and renames it;
- opens Settings and changes the text size;
- opens a workspace's tabs with Ctrl+O;
- makes and names a workspace in the Workspaces window, undoes both, and redoes both;
- checks the workspace files on disk.

The exit status is the verdict, and the screenshots land in `mainframe-gui/target/check`. It runs the native debug
build by default (build that first, below); `checks\main-path.cmd jvm` or `checks/main-path.sh mvn exec:exec -pl
mainframe-gui` runs it on the JVM. What a shell prints is not checked, since a script cannot read a terminal's text
yet (docs/framework-notes.md, FN-5).

## Keys

Every command is an action on the framework's key map, with a name and chords that are yours to change from the
title bar. **While a terminal has the keyboard, every key is the shell's but these:**

| Action | Keys it starts with |
| --- | --- |
| Copy the selection | Ctrl+Shift+C |
| Paste | Ctrl+Shift+V |
| Scroll back / on a page | Shift+PageUp / Shift+PageDown |
| Show the action bar and go to its field; from the field, hide it | Ctrl+Shift+B |

So Ctrl+C, Ctrl+V, Ctrl+W and Esc reach the program as themselves (vim, emacs, tmux, PSReadLine). **MainFrame's own
chords work in the action bar's field**, Ctrl+Shift+B away:

| Action | Keys it starts with |
| --- | --- |
| Send the field's text to the tab in front, and run it | Ctrl+Enter |
| Larger, smaller, normal text | Ctrl+= / Ctrl+- / Ctrl+0, and the numpad's |
| New tab | Ctrl+Shift+T, Ctrl+T |
| Close the tab, after asking | Ctrl+W |
| Close the tab without asking | Ctrl+Shift+W |
| Rename the tab | Ctrl+Shift+R |
| Next / previous tab | Ctrl+Tab / Ctrl+Shift+Tab |
| Open a workspace or a folder | Ctrl+O |
| Settings | Ctrl+, |

The text size is the terminal's own (14 to 24 px), not the window's zoom, since a terminal is a grid of cells. The
**Terminal** menu, after the window's name in the title bar, has the tab and text commands too.

The switch that handed every key to the shell is gone (docs/passthrough.md has its history): the terminal has them, and the field has MainFrame's.

A right-click copies the selection, or pastes when nothing is selected.

## Macros

The action bar holds your macro buttons, above its field. The **+** after them makes one and opens it in the **Macro**
window: its label, an icon from the library, a colour, an effect, the keys it presses in the tab in front, and a
question to ask first (blank for none). Each is changed as you touch it, and the keys say there and then if one is
spelled wrong. A macro's right-click menu has *Edit macro…*, *Move left*, *Move right* and *Delete…* (which asks).

They are kept in `~/.mainframe/macros.csv`, which you can also edit by hand while MainFrame is closed. A row is a
button: its `label`, `icon` (one of the names in `MacroLook`, such as `play`, `refresh`, `trash`), `colour` (`ink`,
`blue`, `teal`, `green`, `amber`, `orange`, `red`, `violet`), `effect` (`plain`, `glow`, `shadow`, `bold`), `keys`,
and `confirm`:

```
label,icon,colour,effect,keys,confirm
Status,refresh,teal,glow,git status{Enter},
Quit vim,stop,red,bold,{Esc}:q!{Enter},Leave without saving?
```

Keys are text as itself, and in braces a key with any of Ctrl, Alt and Shift: `{Enter}`, `{Esc}`, `{Tab}`, `{Up}`,
`{Ctrl+C}`, `{Alt+B}`, `{F5}`; `{{}` is a brace.

**A macro can run a script instead**: *Does* → *Runs a script* in the Macro window, then *Choose…* one you have, or
*New script*, which makes one in `~/.mainframe/macros/`, named from the label and in the language of the shell new
tabs run, and opens it in VexelRay IDE. *Edit* there, or *Edit script* on the macro's menu, opens it again. Clicking
the macro types the script's command line at the prompt of the tab in front, so it runs in that tab's shell, in its
folder, and can change both: `& '…\build.ps1'` in PowerShell, `call "…\build.cmd"` in Command Prompt, `. '…/build.sh'`
in bash and zsh. In the file it is the `script` column. More on all of it in [docs/action-bar.md](docs/action-bar.md).

## Tabs

`--dir=<folder>` (again for more) and `--dirs=<file>` (a folder per line, relative to the file) open a tab per
folder; with neither, one tab in the folder chosen in Settings (your home folder unless you chose another). The + at
the bar's end, or Ctrl+Shift+T, opens one more there. A tab's header is the name you gave it (Ctrl+Shift+R, a double-click, or its header's
right-click menu; a blank name hands it back), else the title its program gives itself, else its folder's name.

A tab whose shell exits closes, and the last one closes the window. Closing a tab you have pressed Enter in asks
first, since something may still be running in it; so does closing the window with such a tab, by any way out.
Ctrl+Shift+W closes without asking.

## Settings

**Settings…** in the Terminal menu, or Ctrl+,, opens the settings window; a second time brings it to the front. It
has the text size (14 to 24 px, which Ctrl+= and Ctrl+- walk too), the tab motion (slide, fade or none), the shell
new tabs run (this platform's: Windows PowerShell, PowerShell 7 when it is on the PATH, Command Prompt), and the folder
they start in (your home folder unless another is chosen). A change applies at once and is saved in the framework's
store, `~/.mainframe/settings.properties`, under 0.1's keys, so a 0.1 MainFrame's choices carry over. A command line
given when launching MainFrame runs instead of the chosen shell, for that run only, and the window says so.

The key bindings are the app menu's (click the window's name in the title bar): **Key bindings…**.

## Workspaces

A workspace is a saved list of folders, opened with `mainframe --workspace=<name>`, or at every launch that names no
folder or workspace when Settings' **Open at launch** says so: one tab per folder, in order, each named as the
workspace names it (a blank name is the folder's). Each is a CSV file in `~/.mainframe/workspaces/<name>.csv`, as in
0.1, which a 0.1 MainFrame and this one share:

```
name,path,env
,C:\work\api,api-3f9c2a.ps1
web,C:\work\web-frontend,web-8d01b7.ps1
```

### Environment scripts

Every tab of a workspace sources its environment scripts as its shell starts:
- **the workspace's**, `<name>.env.ps1` (or `.env.sh` for bash and zsh);
- **then its own**, `<name>.env/<env>.ps1`, found by the row's `env` key, so it stays the tab's through renaming,
  reordering and a new folder.

Each script has a region MainFrame rewrites, which sets `MAINFRAME_WORKSPACE`, `MAINFRAME_TAB` and
`MAINFRAME_TAB_FOLDER`; your lines go below it. A `+` tab in a workspace window sources the workspace's script only.

A tab whose command line cannot source them starts without them and says so in a band above its terminal, which its ×
puts away. That is a command line given at launch, or a shell other than PowerShell, bash or zsh.

**Edit environment…** opens a script in VexelRay IDE, made with its region if it is not there yet:
- *Edit environment…* on a tab's header opens the tab's own script;
- *Edit workspace environment…* opens the workspace's;
- the Workspaces window has both, on a card's menu and on the button below the cards.

Without VexelRay IDE installed, a dialog says where the script is.

### Typing a file's name into the first tab

`mainframe --insert-path=<file>` types the file's name, quoted for the shell, on the first tab's input line once its
prompt is drawn: the shell has written, then been quiet for 300 ms. The cursor goes to the start of the line, so you
type the command in front of the name. It never presses Enter, and types nothing at all if you type first.

The file must be in the folder the first tab starts in, and the shell must be one MainFrame can quote for (PowerShell
or Command Prompt). Otherwise the tab says why it typed nothing.

### Opening a workspace

**Ctrl+O** (or *Open…* in the Terminal menu) lists the workspaces after an *Open folder…* row: Enter, or a
double-click, opens one in a new MainFrame window, and Ctrl+Enter, or the row's menu, opens its tabs in this one.
With no workspace saved, Ctrl+O goes straight to the folder picker. If the window still has only the plain tab it
started with, and nothing has been typed into it, what Ctrl+O opens takes its place; when that is a new window, this
one closes with it.

### Editing workspaces

The **Workspaces** window opens from *Workspaces…* in the Terminal menu, from *Edit…* on a workspace's row in Ctrl+O,
or from Ctrl+O's *New workspace…* row.

- **On the left**, the workspaces, with *launch* beside the one Settings opens at launch. A row's menu opens, renames
  or deletes a workspace, and Delete deletes the selected one without asking.
- **On the right**, the one selected. Its name is a heading you click (or Ctrl+Shift+R) to rename.
- **Its folders are cards.** Drag one, or use Alt+Up and Alt+Down, to reorder. A card's ⋯ menu, or a right-click,
  renames its tab, gives it another folder or removes it. *Add folder…* adds one at the end.

Everything is saved as it is done. Ctrl+Z and Ctrl+Y undo and redo every change, deleting a workspace included: a
deleted workspace waits in `workspaces/.deleted` with its scripts for 30 days. The line at the bottom says what the last
change was.

## A native executable

Two builds, made with GraalVM native-image (a GraalVM JDK as `JAVA_HOME`, and Visual Studio with the "Desktop
development with C++" workload):

```
native-build.cmd -Pnative-release package -DskipTests   # mainframe-gui/target/mainframe.exe        what ships: no console
native-build.cmd -Pnative package -DskipTests           # mainframe-gui/target/mainframe-debug.exe  a console: prints the automation port line
```

Both carry the automation sockets, off until asked for ([Automation](#automation)), so ottermate can drive either.

On Linux there is one build, with no console subsystem or icon step to choose, and plain `mvn`:

```
mvn -Pnative-linux package -DskipTests                  # mainframe-gui/target-linux/mainframe
```

`native-build.cmd` is `mvn` inside a Visual Studio developer environment: native-image needs the MSVC `link.exe` and
the icon step needs `rc.exe`, and neither is on `PATH` in a plain shell. Under Git Bash it is worse, since coreutils'
own `link.exe` comes first. The script finds `vcvars64.bat` with `vswhere`, loads it, and runs `mvn` with the
arguments it was given (`./native-build.cmd ...` from Git Bash). Plain `mvn` works too from a developer prompt; from
anywhere else the icon step stops and says to use the script.

This program has no native-image metadata and no FFM flags of its own, and needs none. Each library carries what it
needs in its own jar (`META-INF/native-image/<groupId>/<artifactId>/`): its downcalls, its resources, and the FFM flags
(`-H:+ForeignAPISupport`, shared arenas, `--enable-native-access`), which native-image merges from every jar on the
class path. The Windows pseudoconsole's kernel32 downcalls, which MainFrame once carried for itself (FN-22), are
`vex-suite-common-pty-windows`'s now. The processor registers the icon. If a native run fails on something the JVM run
did not (a `Missing...RegistrationError`), run it on a JVM under `-agentlib:native-image-agent=config-output-dir=...`,
do the thing that failed, and put only the entries that name this program in
`mainframe-gui/src/main/resources/META-INF/native-image/dev.mainframe/mainframe/reachability-metadata.json`. An entry
naming a library belongs in that library's jar; write it up in `docs/framework-notes.md` instead.

## The icon

`mainframe-gui/src/main/rc/mainframe.ico` is the application's mark, and it is one file read three ways: the window and its
taskbar button wear it (`@VexelApp(icon = MainFrame.ICON)`; the pom puts it on the class path), and so does the
title bar the framework draws; the `.exe` links it (`src/main/rc/mainframe.rc`), and so Explorer, a shortcut and a
pinned button show it too. It starts as the framework's "new app" mark, whose source is `mainframe.svg` beside it.

A second window — a viewer, a settings window — wears the window mark, on the taskbar and in its title bar, with
nothing to write: declare it in a recipe with `windows.named(...)`, and the framework builds its tree and claims it
wearing `shell.windowMark()`. That mark is this same one unless
a `mainframe-window.ico` sits beside it, which is then found by name and registered for the native image with
the mark. The VexelRay suite's applications ship one: a band of the application's colour over its glyph, so a
second window reads as its own and is still told apart from the main one.

To make it yours, draw a 64x64 SVG and render it at every size Windows asks for, 16 to 256 px, into that `.ico` —
`vex-suite-common`'s `tools/Ico.java` does exactly this, from each size's own rasterisation rather than shrinking the
largest. Replace the file, and the window and the executable change together. An `.ico` or `.png` that is missing is
a compile error; one that does not decode costs the window its mark, logged, and nothing else.

Run from `mvn exec:exec`, the process is `java.exe`, so the window and its taskbar button wear the mark but Windows
groups the button with other Java programs, and pinning it pins Java. The native executable has neither problem.

## How it is put together

The shape of `vexelray-framework`'s `vexel-desktop` template: two modules, split where the dependency edge falls, and
parts that never hold each other and talk only by messages (every message is a record in `-core`'s `Messages.java`).
[docs/shape.md](docs/shape.md) draws one tab from end to end.

**`mainframe-core`**, which builds against no widget, so its tests need no window:

| Piece | What it is |
| --- | --- |
| `Frame` | The controller, on the logic lane: which tabs there are, what each runs, and when its shell starts (on its screen's first size, so a program never starts at a guessed size), and when closing asks first |
| `Shell` | A tab's program on a pseudo-terminal: a `@Source` that reads what it writes and a `@Destination` that writes what is typed and its size, one per tab, keyed by its id. The framework holds each tab's connection. It sends no more than two `Output`s ahead of what the view says it has `Shown`, so a program writing faster than the screen waits on its terminal |
| `ReadStartup`, `Folders` | A job: what the launch asked for, and the folders `--dir` and `--dirs` name |
| `SaveSettings`, `PrefsStore` | A job that saves the settings, and the store's keys, 0.1's, in one place |
| `PrepareShell` | A job: a tab's command line, with its workspace's environment scripts sourced |
| `ListWorkspaces`, `LoadWorkspace`, `LaunchWindow`, `SelfLaunch` | Jobs for Ctrl+O: the workspaces, one of them, and another MainFrame on one |
| `Workspaces` | The Workspaces window's controller, on the logic lane beside the frame: which workspaces there are, every change to them, one disk job at a time, and the journal its undo walks |
| `GatherWorkspaces`, `WriteWorkspace`, `MakeWorkspace`, `MoveWorkspace`, `StashWorkspace`, `RestoreWorkspace`, `PruneDeleted` | Its jobs: read them all, save one, make, rename, put aside, bring back, and clear what was put aside a month ago |
| `EnvScripts.edit` | What *Edit environment…* opens: the workspace's script, or a row's found by its key, made if need be |
| `Workspace`, `WorkspaceStore`, `EnvScripts`, `InsertPath` | 0.1's, as they were: the CSV files, their folder, the scripts, what `--insert-path` may type |
| `Command` | MainFrame's own command line, taken out before the framework reads the rest |
| `Messages`, `Core` | Every message, and the list of this module's parts the processor builds |

**`mainframe-gui`**:

| Piece | What it is |
| --- | --- |
| `MainFrame`, `MainFrameApp` | The entry point, which splits the command line, and the declaration the wiring is generated from |
| `View` | A `@View` on the GUI thread: a `TerminalScreen` (vex-suite-common-tty) per tab, what the program wrote fed to it, and what it sends forwarded to the tab's shell with the tab's id |
| `Ui`, `Recipes` | The title bar over the tab bar, built once; and the parts |
| `SettingsPage`, `SettingsView` | The settings window, declared by name in `Recipes`, and its own `@View` |
| `OpenPage`, `OpenView` | The Open dialog (Ctrl+O), declared by name in `Recipes`, and its own `@View` |
| `WorkspacesPage`, `WorkspacesView`, `Journaled` | The Workspaces window, declared by name in `Recipes`; its own `@View`; and the history entry that asks `Workspaces` to undo a step |
| `OpenScript`, `Vex`, `InsertText` | A job that makes a script and opens it in VexelRay IDE (found by the suite's install record); and what `--insert-path` sends the shell |
| `Intent`, `Look`, `Type`, `Motion`, `Landmarks` | The key map's commands, the colours, the faces and sizes, the tempo, and the names a script may use |

## The stack

Everything below is installed locally rather than downloaded, so `mvn install` in each of those projects has to have
happened at least once. If the build cannot resolve them, that is why.

No dependency here names a version. The parent pom imports `vexelray-bom`, which fixes the version of every library
in the stack, the ones this project reaches through others included, so the whole stack moves together: to build
against a newer one, change `vexelray-bom.version`. Only the stack's two build plugins (vexelray-build's and the icons
plugin) name a version of their own, because a BOM cannot manage a plugin.

| what | why it is here |
| --- | --- |
| `vexelray-framework-api`, `vexelray-gui-core` | all `-core` builds against: the framework's annotations, and the values (a span, a colour, the settings store) and the bus that are safe from any thread |
| `vexelray-framework-shell`, `-automation`, `-processor` | the application edge, the driving socket, and the processor that checks both modules and writes the wiring |
| `vexelray-gui-widget` | the widgets: `Tabs`, `ListView`, `Board` and its decks, `TextField`, `Segment`, `Select`, `Button` |
| `vex-suite-common-tty`, `-pty-windows`, `-pty-linux` | the terminal: `TerminalScreen`, the emulator it draws, and the pseudo-terminal per platform |
| `vexelray-gui-krono` | the clock: every transition and cue |
| `vexelray-gui-automation` | driving the running app the way a person does — a debugging instrument |
| `tactroller-atchung` | keyboard and pointer input onto an atchung bus (brings `atchung-core`) |
| `tactroller-clipboard` | the OS clipboard, with no input-subsystem coupling |
| `vexelray-os-*`, `tactroller-*` | picked by an OS-activated profile; exactly one activates |

## Automation

MainFrame can be driven and read from outside, by a script, a macro or an agent, through the framework's two loopback
sockets: **remote control** (the keys, clicks and reads a person has) and **diagnostics** (the flight recorder, the
log, the Inspector). Both are in every build, the release one too, and both start off.

- **Switched on by hand**: the plug in the title bar opens the switches, one per socket, each with a port (blank for
  a free one).
- **Switched on at launch**, for an agent that means to: `--automation=0` (both, on a free port),
  `--automation.control=<port>`, `--automation.diagnostics=<port>`, or `VEXELRAY_AUTOMATION=0` in the environment.
  **The diagnostics socket is all the Inspector needs**: a run that opens it at launch records everything the
  Inspector reads, whatever `-Dprobe` says, so there is nothing else to set.
- **Not there at all**: `--automation.available=none` (or `control`, or `diagnostics`), or
  `VEXELRAY_AUTOMATION_AVAILABLE` in the environment. A socket that is not available cannot be switched on by
  anything, and with neither available the plug is gone.

Whatever turned it on, **the plug's lamps say what each socket is doing**, remote control's (red) left of the plug and
diagnostics' (blue) right:

| Lamp | Means |
| --- | --- |
| none | off, and nothing has connected to it this session |
| ring | open, and nothing has connected yet |
| filled ring | open, and something is connected now |
| ring with a grey dot | open; something was connected and has gone |
| grey dot | off, after something had connected to it this session |

The plug's tooltip and the switches' window say the same in words, with the port and how many are connected.

## Taking a screenshot

Screenshots are `ottermate`'s, and only its: it photographs the running window on the application's own device, so
the picture is right about content as well as chrome. There is no `--capture` flag in this project on purpose.

```
ottermate shot out.png --launch mvn compile exec:exec -Dautomation=0
```

Say what the picture is *of* with options, and `ottermate` sets it first and stops if it cannot. Everything before
`--launch` is ottermate's; everything after it is the application's command line (on Windows, `mvn.cmd`):

```
ottermate --zoom 1.5 --dpi 2 --size 1600x900 shot big.png --launch ...   # pixels
ottermate --size 36emx20em shot smallest.png --launch ...                # the minimum, in em
```

The landmarks in `Landmarks.java` are the names a script uses: `await terminal` waits for the tab in front to exist,
and `click tabs` reaches the bar. A terminal's text and a tab's header are not readable by `await` yet
(docs/framework-notes.md, FN-5 and FN-23), so a
script cannot wait for a prompt or for a tab. `ottermate help` lists every verb.

## Logging

The framework configures logging for you, before anything else runs, and the defaults follow what kind of run it is:

| Run | Console | File |
| --- | --- | --- |
| a test | warnings | none |
| from your checkout (`mvn exec:exec`) | info | `mainframe-gui/target/logs/mainframe.log`, debug |
| driven by `ottermate` or `-Dautomation` | debug | `…/mainframe.log`, **trace**, with a probe trace beside it |
| a native image | warnings | `~/.mainframe/logs/mainframe.log`, info |

Write to it with a logger, not `System.out`. The parts do, by area: `mainframe.workspaces`, `mainframe.env`,
`mainframe.settings`, `mainframe.shell`, `mainframe.startup`, `mainframe.vex`:

```java
private static final Log LOG = Log.of("mainframe.workspaces");   // sibarum.probe.Log
LOG.warn("could not save {}", path, exception);               // the exception goes last; its stack reaches the file
```

`--log=debug` (or `off`) changes the level for one launch, and `-Dlog.level.mainframe.workspaces=trace` raises one
logger. Levels, settings and the rules for what belongs at which level are in `atchung/docs/logging.md`.

## The three documents

`docs/framework-notes.md` is every gap in the stack this rebuild met, written down as each workaround was written
(FN-1 to FN-22 for 0.2), each with what the framework could do about it; the framework's own TODO carries them.
`docs/retrospective.md` is the pass over them at the end of each milestone, M0 to M5, and the one the framework reads
first. `docs/TODO.md` is what is known about this application and not done.
