package ru.ik.fileconverter.converter;

import org.openpdf.text.Document;
import org.openpdf.text.Image;
import org.openpdf.text.pdf.PdfWriter;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

@Component
public class ImagePdfConverter implements PdfConverter {

    @Override
    public boolean supports(FileType fileType) {
        return fileType == FileType.JPG || fileType == FileType.PNG;
    }

    @Override
    public byte[] convert(byte[] source) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document();
        PdfWriter.getInstance(document, out);
        document.open();
        try {
            float maxWidth = document.getPageSize().getWidth() - document.leftMargin() - document.rightMargin();
            float maxHeight = document.getPageSize().getHeight() - document.topMargin() - document.bottomMargin();
            Image image = Image.getInstance(source);
            image.scaleToFit(maxWidth, maxHeight);
            document.add(image);
        } catch (IOException e) {
            throw new IllegalStateException("Не удалось прочитать изображение", e);
        }
        document.close();
        return out.toByteArray();
    }
}
