package com.assurance.service.upload;

import com.assurance.exception.BadRequestException;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SpreadsheetUploadReaderTest {
    @TempDir
    Path directory;

    @Test
    void acceptsOrdinaryXlsxAndXlsWithoutChangingCellValues() throws Exception {
        for (boolean modern : new boolean[]{true, false}) {
            Path file = directory.resolve(modern ? "normal.xlsx" : "normal.xls");
            try (var workbook = modern ? new XSSFWorkbook() : new HSSFWorkbook();
                 var output = Files.newOutputStream(file)) {
                workbook.createSheet("Data").createRow(0).createCell(0).setCellValue("Police");
                workbook.write(output);
            }
            try (var opened = SpreadsheetUploadReader.open(file)) {
                assertThat(opened.workbook().getSheetAt(0).getRow(0).getCell(0).getStringCellValue()).isEqualTo("Police");
            }
        }
    }

    @Test
    void rejectsDistantColumnsBeforeBuildingTheWorkbookModel() throws Exception {
        Path file = worksheet("<row r=\"1\"><c r=\"XFD1\"><v>1</v></c></row>");
        assertThatThrownBy(() -> SpreadsheetUploadReader.open(file))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("256 colonnes");
    }

    @Test
    void rejectsSparseRowsAndOversizedRectangles() throws Exception {
        Path file = worksheet("<row r=\"20001\"><c r=\"A20001\"><v>1</v></c></row>");
        assertThatThrownBy(() -> SpreadsheetUploadReader.open(file))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("20 000 lignes");
        Path rectangle = worksheet("<row r=\"10000\"><c r=\"AZ10000\"><v>1</v></c></row>");
        assertThatThrownBy(() -> SpreadsheetUploadReader.open(rectangle))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("250 000 cellules");
    }

    @Test
    void countsActualExpandedBytesRatherThanTrustingCompressedFileSize() throws Exception {
        Path file = directory.resolve("compressed.xlsx");
        try (var zip = new ZipOutputStream(Files.newOutputStream(file))) {
            zip.putNextEntry(new ZipEntry("xl/media/large.bin"));
            byte[] zeros = new byte[8192];
            for (int index = 0; index < 2176; index++) zip.write(zeros);
            zip.closeEntry();
        }
        assertThat(Files.size(file)).isLessThan(100_000);
        assertThatThrownBy(() -> SpreadsheetUploadReader.open(file))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("decompresse");
    }

    private Path worksheet(String rows) throws Exception {
        Path file = Files.createTempFile(directory, "sheet-", ".xlsx");
        try (var zip = new ZipOutputStream(Files.newOutputStream(file))) {
            zip.putNextEntry(new ZipEntry("xl/worksheets/sheet1.xml"));
            zip.write(("<worksheet><sheetData>" + rows + "</sheetData></worksheet>").getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        return file;
    }
}
