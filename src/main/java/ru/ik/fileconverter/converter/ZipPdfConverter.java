package ru.ik.fileconverter.converter;

import lombok.RequiredArgsConstructor;
import org.openpdf.text.Document;
import org.openpdf.text.pdf.PdfCopy;
import org.openpdf.text.pdf.PdfImportedPage;
import org.openpdf.text.pdf.PdfReader;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

@Component
@RequiredArgsConstructor
public class ZipPdfConverter implements PdfConverter {

    private final List<PdfConverter> converters;

    @Override
    public boolean supports(FileType fileType) {
        return fileType == FileType.ZIP;
    }

    @Override
    public byte[] convert(byte[] source) {
        List<byte[]> pdfs = convertEntries(source);
        return merge(pdfs);
    }

    private List<byte[]> convertEntries(byte[] source) {
        List<byte[]> pdfs = new ArrayList<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(source))) {
            ZipEntry entry = zip.getNextEntry();
            while (entry != null) {
                byte[] fileBytes = zip.readAllBytes();
                pdfs.add(convertFile(entry.getName(), fileBytes));
                entry = zip.getNextEntry();
            }
        } catch (IOException e) {
            throw new IllegalStateException("Не удалось прочитать ZIP", e);
        }
        return pdfs;
    }

    private byte[] convertFile(String name, byte[] fileBytes) {
        FileType fileType = FileType.fromPath(name);
        PdfConverter converter = converters.stream()
                .filter(c -> c.supports(fileType))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Нет конвертера для типа " + fileType));
        return converter.convert(fileBytes);
    }

    private byte[] merge(List<byte[]> pdfs) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document();
        try {
            PdfCopy copy = new PdfCopy(document, out);
            document.open();
            for (byte[] pdf : pdfs) {
                PdfReader reader = new PdfReader(pdf);
                for (int page = 1; page <= reader.getNumberOfPages(); page++) {
                    PdfImportedPage importedPage = copy.getImportedPage(reader, page);
                    copy.addPage(importedPage);
                }
                reader.close();
            }
        } catch (IOException e) {
            throw new IllegalStateException("Не удалось склеить PDF", e);
        }
        document.close();
        return out.toByteArray();
    }
}
