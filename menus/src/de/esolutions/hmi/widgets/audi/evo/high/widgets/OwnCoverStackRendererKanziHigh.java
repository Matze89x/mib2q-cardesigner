package de.esolutions.hmi.widgets.audi.evo.high.widgets;
import de.esolutions.hmi.widgets.audi.base.*;
import de.esolutions.hmi.widgets.audi.base.eal.IWrappedTexture;
import de.esolutions.hmi.widgets.audi.evo.high.RedrawContextHigh;
import de.esolutions.hmi.widgets.audi.evo.widgets.CoverStackController;
/** The covers beside a list. Where the page shows the cover itself (OwnPlayer) the MMI's stack only fetches it. */
public class OwnCoverStackRendererKanziHigh extends CoverStackRendererKanziHigh {
    private final CoverStackController covers;
    public OwnCoverStackRendererKanziHigh(CoverStackController c) { super(c); covers = c; }
    /** the cover in front, null if there is none yet */
    public IWrappedTexture front() { IWrappedTexture[] coverItems; try { coverItems = (IWrappedTexture[]) OwnHook.get(this, "coverItems"); } catch (Exception e) { throw new IllegalStateException("no covers: " + e); } IWrappedTexture t = coverItems[covers.getCrossFadeState() == 1 ? 1 : 0]; return t != null ? t : coverItems[0] != null ? coverItems[0] : coverItems[1]; }
    public void hide(boolean b) { if (node != null) node.setVisible(!b); }
    protected void applyProperties(RedrawContextHigh rc) { super.applyProperties(rc); OwnPlayer.changed(covers); }
}
