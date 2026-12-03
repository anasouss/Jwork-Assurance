package com.assurance.service.upload;

import com.assurance.exception.BadRequestException;
import org.apache.poi.hssf.eventusermodel.HSSFEventFactory;
import org.apache.poi.hssf.eventusermodel.HSSFRequest;
import org.apache.poi.hssf.record.BOFRecord;
import org.apache.poi.hssf.record.CellValueRecordInterface;
import org.apache.poi.hssf.record.ExtendedFormatRecord;
import org.apache.poi.hssf.record.MulBlankRecord;
import org.apache.poi.hssf.record.MulRKRecord;
import org.apache.poi.hssf.record.RowRecord;
import org.apache.poi.hssf.record.SSTRecord;
import org.apache.poi.poifs.filesystem.FileMagic;
import org.apache.poi.poifs.filesystem.POIFSFileSystem;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.web.multipart.MultipartFile;

import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipFile;

public final class SpreadsheetUploadReader {
    public static final int MAX_ROWS = 20_000;
    public static final int MAX_COLUMNS = 256;
    public static final long MAX_CELLS = 250_000;
    public static final int MAX_CELL_CHARS = 32_767;
    public static final long MAX_TEXT_CHARS = 5_000_000;
    private static final long MAX_FILE_BYTES = 30L * 1024 * 1024;
    private static final long MAX_BINARY_BYTES = 5L * 1024 * 1024;
    private static final long MAX_EXPANDED_BYTES = 40L * 1024 * 1024;
    private static final long MAX_ENTRY_BYTES = 16L * 1024 * 1024;
    private static final int MAX_SHEETS = 20;

    private SpreadsheetUploadReader() {
    }

    public static OpenedWorkbook open(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) throw new BadRequestException("Selectionnez un fichier Excel");
        checkFileSize(file.getSize());
        Path temporary = Files.createTempFile("spreadsheet-upload-", ".tmp");
        try {
            try (InputStream input = file.getInputStream(); OutputStream output = Files.newOutputStream(temporary)) {
                byte[] buffer = new byte[8192];
                long size = 0;
                int read;
                while ((read = input.read(buffer)) != -1) {
                    size += read;
                    checkFileSize(size);
                    output.write(buffer, 0, read);
                }
            }
            preflight(temporary);
            return new OpenedWorkbook(WorkbookFactory.create(temporary.toFile(), null, true), temporary);
        } catch (IOException | RuntimeException error) {
            Files.deleteIfExists(temporary);
            throw error;
        }
    }

    public static OpenedWorkbook open(Path file) throws IOException {
        preflight(file);
        return new OpenedWorkbook(WorkbookFactory.create(file.toFile(), null, true), null);
    }

    public static BigDecimal boundedDecimal(String value) {
        if (value.length() > 64) throw new NumberFormatException("Valeur numerique trop longue");
        BigDecimal parsed = new BigDecimal(value);
        if (parsed.precision() > 32 || Math.abs((long) parsed.scale()) > 16) {
            throw new NumberFormatException("Precision ou exposant numerique excessif");
        }
        return parsed;
    }

    private static void checkFileSize(long size) {
        if (size > MAX_FILE_BYTES) throw new BadRequestException("Classeur limite a 30 Mo");
    }

    private static void preflight(Path file) throws IOException {
        // Bound expanded data and cell coordinates before POI builds its in-memory model.
        checkFileSize(Files.size(file));
        FileMagic magic;
        try (InputStream input = FileMagic.prepareToCheckMagic(Files.newInputStream(file))) {
            magic = FileMagic.valueOf(input);
        }
        if (magic == FileMagic.OOXML) {
            inspectArchive(file);
        } else if (magic == FileMagic.OLE2) {
            if (Files.size(file) > MAX_BINARY_BYTES) throw new BadRequestException("Classeur XLS limite a 5 Mo; utilisez XLSX pour un fichier plus grand");
            inspectBinary(file);
        } else {
            throw new BadRequestException("Le fichier n'est pas un classeur Excel XLS ou XLSX valide");
        }
    }

    private static void inspectArchive(Path file) throws IOException {
        Budget budget = new Budget();
        XMLInputFactory xml = XMLInputFactory.newFactory();
        xml.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        xml.setProperty("javax.xml.stream.isSupportingExternalEntities", false);
        xml.setXMLResolver((publicId, systemId, baseUri, namespace) -> {
            throw new XMLStreamException("Les references XML externes sont interdites");
        });
        try (ZipFile zip = new ZipFile(file.toFile())) {
            if (zip.size() > 500) throw new BadRequestException("Le classeur contient trop de composants");
            var entries = zip.entries();
            while (entries.hasMoreElements()) {
                var entry = entries.nextElement();
                if (entry.isDirectory()) continue;
                if (entry.getSize() > MAX_ENTRY_BYTES || entry.getSize() > MAX_EXPANDED_BYTES - budget.expanded) {
                    throw new BadRequestException("Le classeur decompresse depasse les limites de traitement");
                }
                String name = entry.getName();
                boolean sheet = name.startsWith("xl/worksheets/") && name.endsWith(".xml");
                if (sheet) budget.startSheet();
                try (InputStream input = new EntryInputStream(zip.getInputStream(entry), budget)) {
                    if (name.endsWith(".xml") || name.endsWith(".rels")) {
                        var reader = xml.createXMLStreamReader(input);
                        try {
                            int depth = 0;
                            int row = 0;
                            int lastColumn = 0;
                            while (reader.hasNext()) {
                                int event = reader.next();
                                if (event == XMLStreamConstants.DTD) throw new BadRequestException("Les DTD sont interdites dans les classeurs");
                                if (event == XMLStreamConstants.START_ELEMENT) {
                                    if (++depth > 64) throw new BadRequestException("Structure XML du classeur trop profonde");
                                    if (reader.getAttributeCount() > 64) throw new BadRequestException("Structure XML du classeur trop complexe");
                                    for (int index = 0; index < reader.getAttributeCount(); index++) {
                                        budget.text(reader.getAttributeValue(index).length());
                                    }
                                    String local = reader.getLocalName();
                                    if ("xl/workbook.xml".equals(name) && "sheet".equals(local)) {
                                        if (++budget.declaredSheets > MAX_SHEETS) throw new BadRequestException("Classeur limite a 20 feuilles");
                                    } else if (sheet && "row".equals(local)) {
                                        String index = reader.getAttributeValue(null, "r");
                                        row = index == null ? row + 1 : Integer.parseInt(index);
                                        lastColumn = 0;
                                        budget.row(row);
                                    } else if (sheet && "c".equals(local)) {
                                        String reference = reader.getAttributeValue(null, "r");
                                        int column = lastColumn + 1;
                                        if (reference != null) {
                                            column = 0;
                                            for (int index = 0; index < reference.length() && Character.isLetter(reference.charAt(index)); index++) {
                                                column = column * 26 + Character.toUpperCase(reference.charAt(index)) - 'A' + 1;
                                                if (column > MAX_COLUMNS) throw new BadRequestException("Classeur limite a 256 colonnes");
                                            }
                                        }
                                        lastColumn = column;
                                        budget.cell(row, column, 1);
                                    } else if ("xl/sharedStrings.xml".equals(name) && "sst".equals(local)) {
                                        String unique = reader.getAttributeValue(null, "uniqueCount");
                                        String count = reader.getAttributeValue(null, "count");
                                        if ((unique != null && Long.parseLong(unique) > 100_000)
                                                || (count != null && Long.parseLong(count) > MAX_CELLS)) {
                                            throw new BadRequestException("La table des textes du classeur depasse les limites de traitement");
                                        }
                                    } else if ("xl/sharedStrings.xml".equals(name) && "si".equals(local)) {
                                        if (++budget.strings > 100_000) throw new BadRequestException("Trop de textes distincts dans le classeur");
                                    } else if ("xl/styles.xml".equals(name) && "xf".equals(local)) {
                                        if (++budget.styles > 10_000) throw new BadRequestException("Trop de styles dans le classeur");
                                    }
                                } else if (event == XMLStreamConstants.END_ELEMENT) {
                                    depth--;
                                } else if (event == XMLStreamConstants.CHARACTERS || event == XMLStreamConstants.CDATA) {
                                    budget.text(reader.getTextLength());
                                }
                            }
                        } finally {
                            reader.close();
                        }
                    }
                    input.transferTo(OutputStream.nullOutputStream());
                } catch (XMLStreamException | NumberFormatException invalid) {
                    throw new BadRequestException("Le contenu XML du classeur est invalide");
                }
            }
        }
    }

    private static void inspectBinary(Path file) throws IOException {
        Budget budget = new Budget();
        HSSFRequest request = new HSSFRequest();
        request.addListenerForAllRecords(record -> {
            if (record instanceof BOFRecord bof && bof.getType() == BOFRecord.TYPE_WORKSHEET) budget.startSheet();
            if (record instanceof RowRecord row) budget.row(row.getRowNumber() + 1);
            if (record instanceof CellValueRecordInterface cell) budget.cell(cell.getRow() + 1, cell.getColumn() + 1, 1);
            if (record instanceof MulRKRecord cells) budget.cell(cells.getRow() + 1, cells.getLastColumn() + 1, cells.getNumColumns());
            if (record instanceof MulBlankRecord cells) budget.cell(cells.getRow() + 1, cells.getLastColumn() + 1, cells.getNumColumns());
            if (record instanceof ExtendedFormatRecord && ++budget.styles > 10_000) {
                throw new BadRequestException("Trop de styles dans le classeur");
            }
            if (record instanceof SSTRecord strings) {
                if (strings.getNumUniqueStrings() > 100_000) throw new BadRequestException("Trop de textes distincts dans le classeur");
                for (int index = 0; index < strings.getNumUniqueStrings(); index++) {
                    int length = strings.getString(index).getCharCount();
                    if (length > MAX_CELL_CHARS) throw new BadRequestException("Texte de cellule trop long");
                    budget.text(length);
                }
            }
        });
        try (POIFSFileSystem filesystem = new POIFSFileSystem(file.toFile(), true)) {
            new HSSFEventFactory().processWorkbookEvents(request, filesystem);
        }
    }

    private static final class Budget {
        private long expanded;
        private long cells;
        private long text;
        private int sheets;
        private int declaredSheets;
        private int strings;
        private int styles;
        private int rows;
        private int columns;

        void startSheet() {
            if (++sheets > MAX_SHEETS) throw new BadRequestException("Classeur limite a 20 feuilles");
            rows = 0;
            columns = 0;
        }

        void row(int row) {
            if (row <= 0 || row > MAX_ROWS) throw new BadRequestException("Classeur limite a 20 000 lignes par feuille");
            rows = Math.max(rows, row);
            checkRectangle();
        }

        void cell(int row, int column, int count) {
            row(row);
            if (column <= 0 || column > MAX_COLUMNS) throw new BadRequestException("Classeur limite a 256 colonnes");
            columns = Math.max(columns, column);
            cells += count;
            if (cells > MAX_CELLS) throw new BadRequestException("Classeur limite a 250 000 cellules au total");
            checkRectangle();
        }

        private void checkRectangle() {
            if ((long) rows * columns > MAX_CELLS) throw new BadRequestException("La surface de la feuille depasse 250 000 cellules");
        }

        void text(int count) {
            text += count;
            if (text > MAX_TEXT_CHARS) throw new BadRequestException("Le classeur contient trop de texte");
        }
    }

    private static final class EntryInputStream extends FilterInputStream {
        private final Budget budget;
        private long size;

        EntryInputStream(InputStream input, Budget budget) {
            super(input);
            this.budget = budget;
        }

        private void counted(int count) {
            if (count <= 0) return;
            size += count;
            budget.expanded += count;
            if (size > MAX_ENTRY_BYTES || budget.expanded > MAX_EXPANDED_BYTES) {
                throw new BadRequestException("Le classeur decompresse depasse les limites de traitement");
            }
        }

        @Override
        public int read() throws IOException {
            int value = in.read();
            if (value != -1) counted(1);
            return value;
        }

        @Override
        public int read(byte[] bytes, int offset, int length) throws IOException {
            int read = in.read(bytes, offset, length);
            counted(read);
            return read;
        }

        @Override
        public long skip(long count) throws IOException {
            byte[] buffer = new byte[8192];
            long skipped = 0;
            while (skipped < count) {
                int read = read(buffer, 0, (int) Math.min(buffer.length, count - skipped));
                if (read == -1) break;
                skipped += read;
            }
            return skipped;
        }
    }

    public record OpenedWorkbook(Workbook workbook, Path temporary) implements AutoCloseable {
        @Override
        public void close() throws IOException {
            try {
                workbook.close();
            } finally {
                if (temporary != null) Files.deleteIfExists(temporary);
            }
        }
    }
}
