package de.esolutions.hmi.widgets.audi.evo.high.widgets;
import de.esolutions.hmi.widgets.audi.base.OwnTheme;
import de.esolutions.hmi.widgets.audi.base.widgets.AbstractWidgetController;
import de.esolutions.hmi.widgets.audi.evo.high.RedrawContextHigh;
import de.esolutions.hmi.widgets.audi.evo.widgets.*;
import java.util.*;
/** The heading of every page: on the left, over the lists, not in the middle. */
public class OwnTitleBarRendererHigh extends TitleBarRendererHigh {
    public OwnTitleBarRendererHigh(TitleBarWidget w) { super(w); }
    protected void applyProperties(RedrawContextHigh rc) {
        super.applyProperties(rc);
        if (OwnTheme.on()) try {
            TitleBarWidget w = (TitleBarWidget) controller; int x = 9999; List[] all = { w.getLeftIconWidgets(), w.getBreadcrumbWidgets(), w.getTitleWidgets() };
            for (int i = 0; i < all.length; i++) for (Iterator k = all[i].iterator(); k.hasNext();) { AbstractWidgetController c = (AbstractWidgetController) k.next(); if (c.shouldRender() && c.getWidth() > 0 && !(c instanceof IEmptyableWidget && !((IEmptyableWidget) c).hasContent())) x = Math.min(x, c.getX()); }
            if (x < 9999 && node != null) node.setPosition(68f - x, node.getY(), 0f);
        } catch (Throwable t) { OwnTheme.fail("title", t); }
    }
}
