package ru.ik.fileconverter.converter;

public interface PdfConverter {

    boolean supports(FileType fileType);

    byte[] convert(byte[] source);
}
