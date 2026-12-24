package edu.cnu.mdi.spins.view;

import java.util.List;

import edu.cnu.mdi.view.AbstractViewInfo;
import edu.cnu.mdi.view.BaseView;
import edu.cnu.mdi.view.InfoDialogHelper;

/** What the information pages of this program's views have in common: bullets in named sections. */
abstract class SpinsInfo extends AbstractViewInfo {

    /** The key that goes with letters in menu shortcuts. */
    static final String MENU_KEY = System.getProperty("os.name", "").startsWith("Mac") ? "Cmd" : "Ctrl";

    /** Bullets under a heading. All of it is plain text. */
    record Section(String heading, List<String> bullets) {

        static Section of(String heading, String... bullets) {
            return new Section(heading, List.of(bullets));
        }
    }

    /** How to use the view. */
    abstract List<Section> usage();

    /** The physics behind it. */
    abstract Section physics();

    @Override
    public final String getUsageHtml() {
        StringBuilder html = new StringBuilder();
        for (Section section : usage()) {
            html.append("<p><b>").append(escape(section.heading())).append("</b></p>");
            append(html, section.bullets());
        }
        html.append("<div class='sectionTitle'>").append(escape(physics().heading())).append("</div>");
        append(html, physics().bullets());
        return html.toString();
    }

    private static void append(StringBuilder html, List<String> bullets) {
        html.append("<ul>");
        bullets.forEach(bullet -> html.append("<li>").append(escape(bullet)).append("</li>"));
        html.append("</ul>");
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    @Override
    protected String getAccentColorHex() {
        return "#2b5fb0";
    }

    @Override
    public String getFooter() {
        return "MDI Spins, based on SPINS by Lichun Jia and David H. McIntyre, Oregon State University.";
    }

    /**
     * Shows a view's information. The views of a window share one dialog, and MDI
     * 1.2.5 only brings it forward if this view has used it before, even if it has
     * shown another view's information since. This always fills it in again.
     */
    static void show(BaseView view) {
        InfoDialogHelper.showInfoDialog(view, view.getViewInfo());
    }
}
