package de.esolutions.hmi.widgets.audi.evo.high.widgets;
import de.esolutions.hmi.widgets.audi.base.*;
import de.esolutions.hmi.widgets.audi.evo.widgets.CarViewerController;
/** The MMI's 3D car in drive select and the car menu: all as it is, OwnCar is told of each change and puts the lamps over the car, Halo's ring moves with it. */
public class OwnCarViewerRendererHigh extends CarViewerRendererHigh {
    private final CarViewerController car;
    public OwnCarViewerRendererHigh(CarViewerController c) { super(c); car = c; }
    private void look() { try { OwnPage.moved(); } catch (Throwable t) { OwnTheme.fail("ring", t); } try { OwnCar.look(getEALManager(), car); } catch (Throwable t) { OwnCar.giveUp(t); } }
    public void render(RedrawContext rc) { super.render(rc); look(); }
    public void setVisible(boolean on) { super.setVisible(on); look(); }
    public void setCarMenuIndex(int n) { super.setCarMenuIndex(n); look(); }
    public void setMode(int n) { super.setMode(n); look(); }
    public void setViewSizeTargetChanged(int n, boolean b) { super.setViewSizeTargetChanged(n, b); look(); }
    public void setDriveSelectValues(int a, float b, float c, int d, int e, int f, int g, int h, int i, boolean j, boolean k, boolean l) { super.setDriveSelectValues(a, b, c, d, e, f, g, h, i, j, k, l); look(); }
    public void disconnect() { super.disconnect(); look(); }
}
