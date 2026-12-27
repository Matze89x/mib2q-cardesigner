package de.esolutions.hmi.widgets.audi.evo.high.widgets;
import de.esolutions.hmi.widgets.audi.base.OwnTheme;
import de.esolutions.hmi.widgets.audi.evo.high.RedrawContextHigh;
import de.esolutions.hmi.widgets.audi.evo.widgets.GlassplateController;
/** The box of the options behind the right key: as the pages' frame, but the MMI has a glass of its own for it. */
public class OwnOptionPlateRendererHigh extends OwnGlassplateRendererHigh {
    public OwnOptionPlateRendererHigh(GlassplateController c) { super(c); }
    protected String getTemplateNodePath() { return "Prefabs/generic_glassPlate_optionsDrawer"; }
    protected String getEALNodeName() { return "optionDrawerGlassPlate"; }
    protected void applyProperties(RedrawContextHigh rc) {
        super.applyProperties(rc); if (OwnTheme.on()) return;
        boolean b = getEALManager().getBackgroundTexture() != null; setProperty("gp_refractHoleX", b ? 130f : 0f); setProperty("gp_refractHoleY", b ? 180f : 0f);
    }
}
