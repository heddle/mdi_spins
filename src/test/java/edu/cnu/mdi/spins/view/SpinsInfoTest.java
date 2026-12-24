package edu.cnu.mdi.spins.view;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.stream.Stream;

import javax.swing.text.html.HTMLDocument;
import javax.swing.text.html.HTMLEditorKit;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** The information pages, as Swing reads them. */
class SpinsInfoTest {

    static Stream<SpinsInfo> pages() {
        return Stream.of(new BenchViewInfo(), new FringeViewInfo(), new BlochViewInfo());
    }

    @ParameterizedTest
    @MethodSource("pages")
    void everythingIsShownAsWritten(SpinsInfo info) throws Exception {
        HTMLEditorKit kit = new HTMLEditorKit();
        HTMLDocument page = (HTMLDocument) kit.createDefaultDocument();
        kit.read(new java.io.StringReader(info.getAsHTML()), page, 0);
        String text = page.getText(0, page.getLength());

        assertTrue(text.contains(info.getTitle()));
        assertTrue(text.contains(info.getPurpose()));
        for (SpinsInfo.Section section : Stream.concat(info.usage().stream(), Stream.of(info.physics())).toList()) {
            assertTrue(text.contains(section.heading()), section.heading());
            for (String bullet : section.bullets()) {
                assertTrue(text.contains(bullet), bullet);
            }
        }
        info.getKeyboardShortcuts().forEach((key, action) -> assertTrue(text.contains(key + " : " + action), key));
        for (String left : List.of("&amp;", "&lt;", "<")) {
            assertFalse(text.contains(left), left);
        }
    }
}
