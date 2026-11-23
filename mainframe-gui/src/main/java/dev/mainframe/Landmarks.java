package dev.mainframe;

/**
 * Every name an automation script may write down, in one place.
 *
 * <p><b>A ref is minted per run; a landmark still means something tomorrow.</b> That is the whole distinction
 * (vexelray-gui/docs/automation.md 5), and it is why these are constants rather than string literals scattered
 * through the view: a landmark is a published contract, so renaming one breaks a script somebody else wrote, and
 * the compiler should be the thing that notices.
 *
 * <p>Where you can, carry <em>state in the accessible name</em>. {@code await <landmark> <text>} is how a driver
 * waits for the application to be ready, and it needs no hook when readiness is declared somewhere the read-model
 * can already see.
 */
final class Landmarks {

    /** The tab bar and its pages, the terminals. */
    static final String TABS = "tabs";

    /** The terminal in front. Moves with the front tab, so a script types into whichever is shown. */
    static final String TERMINAL = "terminal";

    /** The + at the tab bar's end: a new tab. */
    static final String NEW_TAB = "new-tab";

    /** The field a tab's new name is typed into, there only while one is. */
    static final String RENAME = "rename";

    /** The action bar under the tabs (docs/action-bar.md), hidden until the person shows it. */
    static final String ACTION_BAR = "action-bar";

    /** The action bar's field: what Send types into the tab in front. */
    static final String ACTION_TEXT = "action-text";

    /** The action bar's Send. */
    static final String ACTION_SEND = "action-send";

    /** The row of the person's macro buttons on the action bar, the + last. */
    static final String MACROS = "macros";

    /** The + at the end of the macros: a new one, opened in the Macro window. */
    static final String NEW_MACRO = "new-macro";

    /** A macro's button, by its place on the bar from 1: {@code macro-1} is the first. */
    static String macro(int place) {
        return "macro-" + place;
    }

    /** The main window's wordmark, in the title bar's lockup. */
    static final String WORDMARK = "wordmark";

    private Landmarks() {
    }
}
