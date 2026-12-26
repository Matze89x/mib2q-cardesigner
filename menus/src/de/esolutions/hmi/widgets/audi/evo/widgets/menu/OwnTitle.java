package de.esolutions.hmi.widgets.audi.evo.widgets.menu;
import de.esolutions.hmi.widgets.audi.base.AbstractWidget;
import de.esolutions.hmi.widgets.audi.base.widgets.AbstractWidgetController;
import de.esolutions.hmi.widgets.audi.evo.widgets.*;
import java.util.*;
/** The piece that is playing, as plain words, from the MMI's own title page: the words from top to bottom, those beside the progress bar are the times. */
public class OwnTitle {
    /** title, artist, album: as many as there are */
    public final List words = new ArrayList(); public String gone, left; public float progress = -1f;
    /** 0..1 while the page changes between list and title */
    public float seen = 1f;
    private final MenuController menu;
    public OwnTitle(MenuController m) { menu = m; }
    public boolean read() {
        words.clear(); gone = null; left = null; progress = -1f; seen = 1f; AbstractWidgetController w = null;
        if (menu instanceof NowPlayingMenuController) {
            NowPlayingMenuController n = (NowPlayingMenuController) menu; if (!n.isNowPlayingActive() || !n.hasFocusedItem()) return false;
            if (n.isNowPlayingAnimationRunning()) seen = Math.max(0f, Math.min(1f, n.getNowPlayingAnimationProgress()));
            MenuItemMetaData d = n.getAnimationManager().getLayoutData().findAnimationItem(n.getFocusedIndex()); w = d == null ? null : d.widget;
        } else { // a page that only has the one piece
            for (Iterator i = menu.getChildren().iterator(); i.hasNext();) { Object o = i.next(); if (o instanceof IMenuItemMultiItem) return false; if (o instanceof MenuItemController) { if (w != null) return false; w = (AbstractWidgetController) o; } }
            if (w == null || bar(w) == null) return false;
        }
        if (w == null) return false;
        ProgressBarController b = bar(w); if (b != null) try { de.esolutions.hmi.widgets.audi.evo.high.widgets.OwnPages.dress(b); } catch (Exception e) { throw new IllegalStateException("bar: " + e); } AbstractWidget times = b == null || b.getParent() == w ? null : b.getParent();
        if (b != null && b.hasContent()) progress = b.getProgress();
        List all = OwnRows.labels(w, 1);
        for (int i = 0; i < all.size(); i++) {
            LabelController l = (LabelController) ((Object[]) all.get(i))[0]; String s = OwnRows.words(l); if (s == null) continue;
            if (times != null && l.getParent() == times) { if (gone == null) gone = s; else left = s; } else if (words.size() < 3 && !words.contains(s)) words.add(s);
        }
        return !words.isEmpty();
    }
    private static ProgressBarController bar(AbstractWidget w) {
        if (w instanceof ProgressBarController) return (ProgressBarController) w;
        for (Iterator i = w.getChildren().iterator(); i.hasNext();) { Object o = i.next(); if (!(o instanceof AbstractWidget)) continue; ProgressBarController b = bar((AbstractWidget) o); if (b != null) return b; }
        return null;
    }
}
