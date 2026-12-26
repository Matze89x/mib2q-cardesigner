package de.esolutions.hmi.widgets.audi.evo.high.widgets;
import de.esolutions.hmi.widgets.audi.evo.high.RedrawContextHigh;
import de.esolutions.hmi.widgets.audi.evo.widgets.ProgressBarController;
/** A player's progress: tells the page, which draws it itself. */
public class OwnProgressBarRendererHigh extends ProgressBarRendererHigh {
    private final ProgressBarController bar;
    public OwnProgressBarRendererHigh(ProgressBarController c) { super(c); bar = c; }
    protected void applyProperties(RedrawContextHigh rc) { super.applyProperties(rc); node.setVisible(!OwnPlayer.changed(bar)); }
}
