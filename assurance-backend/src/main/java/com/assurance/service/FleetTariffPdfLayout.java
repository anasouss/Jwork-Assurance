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

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleUnaryOperator;

final class FleetTariffPdfLayout {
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

    static final class TableDraft {
        private final Table positions;
        private final List<Cell> headers = new ArrayList<>();
        private final List<Cell> body = new ArrayList<>();

        TableDraft(int columns) {
            positions = new Table(columns);
        }

        void addHeaderCell(Cell cell) {
            positions.addHeaderCell(cell);
            headers.add(cell);
        }

        void addCell(Cell cell) {
            positions.addCell(cell);
            body.add(cell);
        }

        FittedTable fit(Document document, float preferredSize) throws IOException {
            PdfFont measurementFont = PdfFontFactory.createFont(StandardFonts.HELVETICA_BOLD);
            int columns = positions.getNumberOfColumns();
            float[] textWidths = new float[columns];
            float[] insets = new float[columns];
            for (Cell cell : headers) {
                measure(cell, measurementFont, textWidths, insets, true);
            }
            for (Cell cell : body) {
                measure(cell, measurementFont, textWidths, insets, false);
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
                    width += textWidths[column] * size + insets[column];
                }
                return width;
            });
            float available = fit.pageSize().getWidth() - margins;
            float[] widths = new float[columns];
            float minimum = 0;
            for (int column = 0; column < columns; column++) {
                widths[column] = textWidths[column] * fit.fontSize() + insets[column];
                minimum += widths[column];
            }
            for (int column = 0; column < columns; column++) {
                widths[column] *= available / minimum;
            }

            Table result = new Table(widths).setWidth(available).setFixedLayout().setKeepTogether(false);
            headers.forEach(cell -> result.addHeaderCell(cell.setFontSize(fit.fontSize())));
            body.forEach(cell -> result.addCell(cell.setFontSize(fit.fontSize())));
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
