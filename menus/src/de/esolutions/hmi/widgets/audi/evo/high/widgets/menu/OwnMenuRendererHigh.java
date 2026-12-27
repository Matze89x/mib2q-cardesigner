package de.esolutions.hmi.widgets.audi.evo.high.widgets.menu;
import de.esolutions.hmi.widgets.audi.base.*;
import de.esolutions.hmi.widgets.audi.evo.high.RedrawContextHigh;
import de.esolutions.hmi.widgets.audi.evo.high.widgets.*;
import de.esolutions.hmi.widgets.audi.evo.widgets.*;
import de.esolutions.hmi.widgets.audi.evo.widgets.menu.*;
/** Every page's list. In the theme "Front" it is drawn large (OwnPage); lists it does not suit stay as the MMI draws them. */
public class OwnMenuRendererHigh extends MenuRendererHigh {
    private static final int[] LIST = { 1, 2, 3, 4, 5 };
    private final MenuController menu; private final OwnRows rows; private OwnPage page; private final OwnTitle title; private OwnPlayer player; private boolean drawn;
    public OwnMenuRendererHigh(MenuController c) { super(c); menu = c; rows = new OwnRows(c); title = new OwnTitle(c); }
    protected void applyProperties(RedrawContextHigh rc) { super.applyProperties(rc); own(); }
    /** true: this page's list is ours just now */
    public boolean drawn() { return drawn; }
    /** also asked by the cursor, which moves between two lines without the list being drawn */
    public void own() {
        if (node == null || nodes[1] == null) return;
        try {
            Object plate = menu.getChildOfRole(4);
            boolean ours = OwnTheme.on() && plate instanceof GlassplateController && !beside(), radio = getInitContext().getScreenID() / 100000 == 1, play = ours && !radio && title.read(), big = ours && !play && rows.read(radio);
            if (page != null && page.made != OwnTheme.now() || player != null && player.made != OwnTheme.now()) drop();
            drawn = big || play; if (plate instanceof GlassplateController && ((GlassplateController) plate).getRenderer() instanceof OwnGlassplateRendererHigh) ((OwnGlassplateRendererHigh) ((GlassplateController) plate).getRenderer()).drawn(drawn); OwnCoverStackRendererKanziHigh covers = covers();
            boolean picture = play || big && (radio || getInitContext().getScreenID() / 100000 == 2) && covers != null; if (covers != null) covers.hide(picture); if (player != null && !picture) player.show(false);
            AbstractWidget c = menu.getChildOfRole(1); int[] k = c == null ? null : c.getColorIndices(), all = getInitContext().getScreen().getCurrentColorPalette(); int color = k != null && k.length > 1 && all.length > k[1] ? all[k[1]] : -1;
            if (picture) { if (player == null) player = new OwnPlayer(getEALManager(), node, getInheritedFont(), this); player.draw(play ? title : null, covers == null ? null : covers.front(), menu.getX(), menu.getY(), color); }
            for (int i = 0; i < LIST.length; i++) if (nodes[LIST[i]] != null) nodes[LIST[i]].setVisible(!drawn);
            if (!big) { if (page != null) page.fade(play ? 1f - title.seen : 0f); return; }
            if (page == null) page = new OwnPage(getEALManager(), node, getInheritedFont(), getInitContext().getScreenID(), this);
            page.picture(picture && covers.front() != null && covers.front().getTexture() != null); page.draw(rows, menu.getX(), menu.getY(), color);
        } catch (Throwable t) { OwnTheme.fail("page", t); try { drop(); for (int i = 0; i < LIST.length; i++) if (nodes[LIST[i]] != null) nodes[LIST[i]].setVisible(true); } catch (Throwable x) { OwnTheme.say("while clearing: " + x); } }
    }
    private OwnCoverStackRendererKanziHigh covers() { java.util.List l = menu.getChildren(); for (int i = 0; i < l.size(); i++) if (l.get(i) instanceof CoverStackController) { Object r = ((CoverStackController) l.get(i)).getRenderer(); return r instanceof OwnCoverStackRendererKanziHigh ? (OwnCoverStackRendererKanziHigh) r : null; } return null; }
    /** the options and the left menu slide in beside a page: too narrow for the large list */
    private boolean beside() { for (AbstractWidget w = menu.getParent(); w != null; w = w.getParent()) if (w instanceof DrawerController) return true; return false; }
    private void drop() { OwnPage p = page; OwnPlayer q = player; page = null; player = null; if (getEALManager() == null) return; if (p != null) p.drop(); if (q != null) q.drop(); }
    public void disconnect() { try { drop(); } catch (Throwable t) { OwnTheme.fail("clearing", t); } super.disconnect(); }
}
