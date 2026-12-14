package com.assurance.service;

import com.itextpdf.io.font.constants.StandardFonts;
import com.itextpdf.kernel.font.PdfFont;
import com.itextpdf.kernel.font.PdfFontFactory;
import com.itextpdf.kernel.geom.PageSize;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.element.Cell;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.element.Table;
import com.itextpdf.layout.element.Text;
import com.itextpdf.layout.property.VerticalAlignment;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.DoubleUnaryOperator;

final class FleetTariffPdfLayout {
    static final String ENERGY_HEADER = "Énergie";
    static final float INSURED_VALUE_EXTRA = 0.25f;
    static final float TOTAL_EXTRA = 0.5f;
    private static final float MIN_FONT_SIZE = 7.5f;

    private FleetTariffPdfLayout() {}

    record Fit(PageSize pageSize, float fontSize) {}

    record FittedTable(PageSize pageSize, Table table) {}

    static Fit fit(float preferredSize, float margins, DoubleUnaryOperator minimumWidth) {
        PageSize a4 = PageSize.A4.rotate();
        for (float size = preferredSize; size >= MIN_FONT_SIZE; size -= 0.25f) {
            if (minimumWidth.applyAsDouble(size) + margins <= a4.getWidth()) {
                return new Fit(a4, size);
            }
        }
        PageSize a3 = PageSize.A3.rotate();
        double requiredWidth = minimumWidth.applyAsDouble(preferredSize) + margins;
        return new Fit(requiredWidth <= a3.getWidth()
                ? a3 : new PageSize((float) Math.ceil(requiredWidth), a3.getHeight()), preferredSize);
    }

    static String unbrokenAmount(String amount) {
        return amount.replace(' ', '\u00a0');
    }

    static String energyLabel(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        String label = value.strip();
        if (!label.equals(label.toUpperCase(Locale.ROOT)) && !label.equals(label.toLowerCase(Locale.ROOT))) {
            return label;
        }
        if (label.matches("(?i)GPL|GNV|GNC|GNL|E85|E10|SP95|SP98")) {
            return label.toUpperCase(Locale.ROOT);
        }
        String lower = label.toLowerCase(Locale.FRENCH);
        return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }

    static final class TableDraft {
        private final Table positions;
        private final List<Cell> headers = new ArrayList<>();
        private final List<BodyCell> body = new ArrayList<>();

        private record BodyCell(Cell cell, float fontExtra) {}

        TableDraft(int columns) {
            positions = new Table(columns);
        }

        void addHeaderCell(Cell cell) {
            positions.addHeaderCell(cell);
            headers.add(cell);
        }

        void addCell(Cell cell) {
            addCell(cell, 0);
        }

        void addCell(Cell cell, float fontExtra) {
            positions.addCell(cell);
            body.add(new BodyCell(cell, fontExtra));
        }

        FittedTable fit(Document document, float preferredSize) throws IOException {
            PdfFont measurementFont = PdfFontFactory.createFont(StandardFonts.HELVETICA_BOLD);
            int columns = positions.getNumberOfColumns();
            float[] textWidths = new float[columns];
            float[] insets = new float[columns];
            for (Cell cell : headers) {
                measure(cell, measurementFont, textWidths, insets, true);
            }
            float[] extraWidths = new float[columns];
            for (BodyCell entry : body) {
                Cell cell = entry.cell();
                measure(cell, measurementFont, textWidths, insets, false);
                if (entry.fontExtra() > 0 && cell.getColspan() == 1) {
                    int column = cell.getCol();
                    extraWidths[column] = Math.max(extraWidths[column],
                            textWidth(cell, measurementFont, false) * entry.fontExtra());
                }
            }
            for (Cell cell : headers) {
                if (cell.getColspan() > 1) {
                    int end = cell.getCol() + cell.getColspan();
                    float current = 0;
                    for (int column = cell.getCol(); column < end; column++) {
                        current += textWidths[column];
                    }
                    float extra = Math.max(0, textWidth(cell, measurementFont, true) - current)
                            / cell.getColspan();
                    for (int column = cell.getCol(); column < end; column++) {
                        textWidths[column] += extra;
                    }
                }
            }

            float margins = document.getLeftMargin() + document.getRightMargin();
            Fit fit = FleetTariffPdfLayout.fit(preferredSize, margins, size -> {
                double width = 0;
                for (int column = 0; column < columns; column++) {
                    width += textWidths[column] * size + extraWidths[column] + insets[column];
                }
                return width;
            });
            float available = fit.pageSize().getWidth() - margins;
            float[] widths = new float[columns];
            float minimum = 0;
            for (int column = 0; column < columns; column++) {
                widths[column] = textWidths[column] * fit.fontSize() + extraWidths[column] + insets[column];
                minimum += widths[column];
            }
            for (int column = 0; column < columns; column++) {
                widths[column] *= available / minimum;
            }

            Table result = new Table(widths).setWidth(available).setFixedLayout().setKeepTogether(false);
            headers.forEach(cell -> result.addHeaderCell(cell.setFontSize(fit.fontSize())));
            body.forEach(entry -> result.addCell(entry.cell().setFontSize(fit.fontSize() + entry.fontExtra())
                    .setVerticalAlignment(VerticalAlignment.MIDDLE)));
            return new FittedTable(fit.pageSize(), result);
        }

        private void measure(Cell cell, PdfFont font, float[] widths, float[] insets, boolean header) {
            if (cell.getColspan() != 1) {
                return;
            }
            int column = cell.getCol();
            insets[column] = Math.max(insets[column], cell.getPaddingLeft().getValue()
                    + cell.getPaddingRight().getValue() + 3);
            widths[column] = Math.max(widths[column], textWidth(cell, font, header));
        }

        private float textWidth(Cell cell, PdfFont font, boolean header) {
            float width = 0;
            for (var child : cell.getChildren()) {
                if (child instanceof Paragraph paragraph) {
                    for (var element : paragraph.getChildren()) {
                        if (element instanceof Text text) {
                            // Ordinary spaces may wrap; grouped monetary values use nonbreaking spaces.
                            for (String part : text.getText().split(header ? "\\R" : "\\s+")) {
                                width = Math.max(width, font.getWidth(part, 1f));
                            }
                        }
                    }
                }
            }
            return width;
        }
    }
}
