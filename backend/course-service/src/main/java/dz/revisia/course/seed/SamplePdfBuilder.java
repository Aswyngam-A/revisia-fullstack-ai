package dz.revisia.course.seed;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

/**
 * Turns a plain text into a real multi-page PDF (used only to create the sample courses).
 * Lines starting with "# " are headings; other lines are paragraphs; blank lines are ignored.
 */
public class SamplePdfBuilder {

    private static final float MARGIN = 56;
    private static final float BODY_SIZE = 11;
    private static final float HEADING_SIZE = 15;

    private record Line(String text, PDFont font, float size, float spaceBefore) { }

    private final PDFont body = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
    private final PDFont bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);

    public void build(String text, Path pdfFile) throws IOException {
        float width = PDRectangle.A4.getWidth() - 2 * MARGIN;
        List<Line> lines = new ArrayList<>();
        for (String raw : text.split("\n")) {
            if (raw.isBlank()) {
                continue;
            }
            boolean heading = raw.startsWith("# ");
            PDFont font = heading ? bold : body;
            float size = heading ? HEADING_SIZE : BODY_SIZE;
            List<String> wrapped = wrap(heading ? raw.substring(2) : raw, font, size, width);
            for (int i = 0; i < wrapped.size(); i++) {
                float before = (i == 0) ? (heading ? 16 : 8) : 0; // space between paragraphs
                lines.add(new Line(wrapped.get(i), font, size, before));
            }
        }

        try (PDDocument document = new PDDocument()) {
            float top = PDRectangle.A4.getHeight() - MARGIN;
            PDPageContentStream out = null;
            float y = 0;
            for (Line line : lines) {
                float leading = line.size() * 1.35f;
                if (out == null || y - line.spaceBefore() - leading < MARGIN) { // new page when full
                    if (out != null) {
                        out.close();
                    }
                    PDPage page = new PDPage(PDRectangle.A4);
                    document.addPage(page);
                    out = new PDPageContentStream(document, page);
                    y = top;
                } else {
                    y -= line.spaceBefore();
                }
                y -= leading;
                out.beginText();
                out.setFont(line.font(), line.size());
                out.newLineAtOffset(MARGIN, y);
                out.showText(line.text());
                out.endText();
            }
            if (out != null) {
                out.close();
            }
            document.save(pdfFile.toFile());
        }
    }

    // Cuts a paragraph into lines that fit the page width
    private List<String> wrap(String paragraph, PDFont font, float size, float width) throws IOException {
        List<String> result = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String word : paragraph.split(" ")) {
            String candidate = current.isEmpty() ? word : current + " " + word;
            if (font.getStringWidth(candidate) / 1000 * size > width && !current.isEmpty()) {
                result.add(current.toString());
                current = new StringBuilder(word);
            } else {
                current = new StringBuilder(candidate);
            }
        }
        if (!current.isEmpty()) {
            result.add(current.toString());
        }
        return result;
    }
}
