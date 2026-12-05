package com.inf.earth.export;

public enum ExportFormat {
    OBJ("obj"),
    PLY("ply");

    private final String extension;

    ExportFormat(String extension) {
        this.extension = extension;
    }

    public String extension() {
        return extension;
    }
}
