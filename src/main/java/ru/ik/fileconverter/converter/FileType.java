package ru.ik.fileconverter.converter;

public enum FileType {
    TXT,
    PNG,
    JPG,
    ZIP;

    public static FileType fromPath(String path) {
        String extension = path.substring(path.lastIndexOf(".") + 1).toUpperCase();
        try {
            return FileType.valueOf(extension);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Неподдерживаемый тип файла: " + path, e);
        }
    }
}
