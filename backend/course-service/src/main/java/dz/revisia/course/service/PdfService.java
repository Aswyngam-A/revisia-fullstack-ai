package dz.revisia.course.service;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;

/** Everything that touches the PDF content (PDFBox). */
@Service
public class PdfService {

    private static final float COVER_DPI = 72; // small image: it is only a thumbnail on the quiz cards

    /** All the text of the PDF. Empty for a scanned PDF (images only). */
    public String extractText(Path pdf) throws IOException {
        try (PDDocument document = Loader.loadPDF(pdf.toFile())) {
            return new PDFTextStripper().getText(document);
        }
    }

    /** Renders page 1 as a PNG file: this is the course cover image. */
    public void renderCover(Path pdf, Path png) throws IOException {
        try (PDDocument document = Loader.loadPDF(pdf.toFile())) {
            BufferedImage image = new PDFRenderer(document).renderImageWithDPI(0, COVER_DPI);
            ImageIO.write(image, "png", png.toFile());
        }
    }
}
