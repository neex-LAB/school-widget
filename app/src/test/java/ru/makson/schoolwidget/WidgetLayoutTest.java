package ru.makson.schoolwidget;

import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.File;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.assertTrue;

/** RemoteViews умеет инфлейтить только классы с аннотацией @RemoteView. */
public class WidgetLayoutTest {

    private static final Set<String> ALLOWED = new HashSet<>(Arrays.asList(
            "FrameLayout", "LinearLayout", "RelativeLayout", "GridLayout",
            "TextView", "ImageView", "ImageButton", "Button", "Chronometer",
            "ProgressBar", "TextClock", "AnalogClock"
    ));

    @Test
    public void widgetLayoutsUseOnlyRemoteViewsClasses() throws Exception {
        for (String name : new String[]{"widget_layout.xml", "widget_layout_wide.xml"}) {
            File file = new File("src/main/res/layout/" + name);
            assertTrue("Файл не найден: " + file.getAbsolutePath(), file.exists());
            Document doc = DocumentBuilderFactory.newInstance()
                    .newDocumentBuilder().parse(file);
            NodeList nodes = doc.getElementsByTagName("*");
            for (int i = 0; i < nodes.getLength(); i++) {
                String tag = ((Element) nodes.item(i)).getTagName();
                assertTrue(name + ": неподдерживаемый тег <" + tag + ">", ALLOWED.contains(tag));
            }
        }
    }
}
