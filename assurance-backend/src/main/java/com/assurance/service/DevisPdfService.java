package com.assurance.service;

import com.assurance.activity.ActivityAction;
import com.assurance.activity.ActivityChange;
import com.assurance.activity.ActivityCommand;
import com.assurance.activity.ActivityModule;
import com.assurance.activity.ActivityRecordType;
import com.assurance.activity.ActivityReference;
import com.assurance.activity.BusinessActivityRecorder;
import com.assurance.activity.ContractActivity;
import com.assurance.dto.request.DevisPdfFilterRequest;
import com.assurance.dto.response.QuittanceResponse;
import com.assurance.entity.AssistanceContrat;
import com.assurance.entity.Client;
import com.assurance.entity.Contrat;
import com.assurance.entity.ContratClient;
import com.assurance.entity.ContratGarantie;
import com.assurance.entity.Remorque;
import com.assurance.entity.Usage;
import com.assurance.entity.Vehicule;
import com.assurance.enums.RoleClientContrat;
import com.assurance.exception.BadRequestException;
import com.assurance.exception.ResourceNotFoundException;
import com.assurance.repository.ContratRepository;
import com.itextpdf.io.font.constants.StandardFonts;
import com.itextpdf.kernel.colors.DeviceRgb;
import com.itextpdf.kernel.font.PdfFont;
import com.itextpdf.kernel.font.PdfFontFactory;
import com.itextpdf.kernel.geom.PageSize;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.borders.SolidBorder;
import com.itextpdf.layout.element.Cell;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.element.Table;
import com.itextpdf.layout.element.Text;
import com.itextpdf.layout.property.HorizontalAlignment;
import com.itextpdf.layout.property.TextAlignment;
import com.itextpdf.layout.property.UnitValue;
import com.itextpdf.layout.property.VerticalAlignment;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class DevisPdfService {

    private static final DeviceRgb ACCENT = new DeviceRgb(28, 55, 92);
    private static final DeviceRgb SOFT_BORDER = new DeviceRgb(215, 224, 236);
    private static final DeviceRgb SOFT_BG = new DeviceRgb(248, 250, 253);
    private static final DeviceRgb TITLE_BG = new DeviceRgb(245, 248, 252);
    private static final DeviceRgb TABLE_BORDER = new DeviceRgb(68, 68, 68);
    private static final DeviceRgb TABLE_HEADER_BG = new DeviceRgb(243, 246, 251);
    private static final DeviceRgb TABLE_ROW_ALT_BG = new DeviceRgb(249, 251, 254);
    private static final DeviceRgb GUARANTEE_HEADER_BG = new DeviceRgb(242, 246, 252);
    private static final DeviceRgb GUARANTEE_GROUP_BG = new DeviceRgb(236, 242, 250);
    private static final DeviceRgb SELECTED_BG = new DeviceRgb(232, 245, 233);
    private static final DeviceRgb ASSISTANCE_BG = new DeviceRgb(255, 248, 220);
    private static final DeviceRgb ASSISTANCE_VALUE_BG = new DeviceRgb(252, 250, 238);
    private static final float TARIFF_FONT_SIZE = 8.5f;
    private static final float CELL_WIDTH_ALLOWANCE = 9f;
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final ContratRepository contratRepository;
    private final ElementFacturableCibleService elementFacturableCibleService;
    private final RichTextPdfRenderer richTextPdfRenderer;
    private final BusinessActivityRecorder businessActivityRecorder;

    @Transactional
    public byte[] generate(Long agenceId, Long contratId, DevisPdfFilterRequest filter) {
        Contrat contrat = contratRepository.findByAgenceIdAndId(agenceId, contratId)
                .orElseThrow(() -> new ResourceNotFoundException("Contrat", contratId));
        if (!Boolean.TRUE.equals(contrat.getProspection())) {
            throw new BadRequestException("Le document devis est disponible uniquement pour une prospection");
        }

        List<Vehicule> vehicules = filterVehicules(contrat, filter);
        List<Remorque> remorques = filterRemorques(contrat, filter);
        byte[] result;
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PdfWriter writer = new PdfWriter(output);
            PdfDocument pdf = new PdfDocument(writer);
            Document document = new Document(pdf, PageSize.A4.rotate());
            document.setMargins(18, 16, 18, 16);
            PdfFont normal = PdfFontFactory.createFont(StandardFonts.HELVETICA);
            PdfFont bold = PdfFontFactory.createFont(StandardFonts.HELVETICA_BOLD);
            document.setFont(normal);

            List<AssistanceContrat> assistances = activeAssistancesFor(contrat, vehicules);
            Map<Long, List<ContratGarantie>> garantiesByVehicule = garantiesByVehicule(contrat, vehicules);
            Map<Long, List<ContratGarantie>> garantiesByRemorque = garantiesByRemorque(contrat, remorques);
            Map<Long, BigDecimal> totalAmountByRemorque = totalAmountByRemorque(contrat, remorques, garantiesByRemorque);
            Map<Long, BigDecimal> assistanceAmountByVehicule = assistanceAmountByVehicule(assistances);
            Map<Long, BigDecimal> totalAmountByVehicule = totalAmountByVehicule(
                    contrat,
                    vehicules,
                    garantiesByVehicule,
                    assistanceAmountByVehicule
            );
            Map<Long, Set<String>> assistanceProductsByVehicule = assistanceProductsByVehicule(assistances);
            List<String> garantieCodes = garantieCodes(contrat, vehicules, remorques, assistances);
            boolean hasDcCapitalColumn = garantieCodes.contains("DC");
            Map<String, String> garantieLabels = garantieLabels(contrat);
            Map<String, Integer> garantieOrder = garantieOrder(garantieCodes);

            Table tarif = buildTarif(document, normal, bold, vehicules, garantiesByVehicule, totalAmountByVehicule,
                    assistanceProductsByVehicule, garantieCodes, hasDcCapitalColumn,
                    remorques, garantiesByRemorque, totalAmountByRemorque);
            writeHeader(document);
            writeContext(document, contrat);
            document.add(tarif);
            document.add(new Paragraph(" "));
            writeLegend(document, garantieCodes, garantieOrder, garantieLabels);

            int sectionIndex = 2;
            List<ContratGarantie> selectedGaranties = new ArrayList<>();
            garantiesByVehicule.values().forEach(selectedGaranties::addAll);
            garantiesByRemorque.values().forEach(selectedGaranties::addAll);
            if (writeFranchises(document, selectedGaranties, garantieCodes, sectionIndex)) {
                sectionIndex++;
            }
            writeAssistances(document, assistances, sectionIndex);

            document.close();
            result = output.toByteArray();
        } catch (Exception ex) {
            throw new BadRequestException("Generation du devis impossible");
        }
        businessActivityRecorder.record(quotePdfActivity(agenceId, contrat, filter, vehicules, remorques));
        return result;
    }

    private ActivityCommand quotePdfActivity(Long agenceId, Contrat contrat, DevisPdfFilterRequest filter,
            List<Vehicule> vehicules, List<Remorque> remorques) {
        boolean byUsage = filter != null && hasIds(filter.getUsageIds());
        boolean byTarget = filter != null && (hasIds(filter.getVehiculeIds()) || hasIds(filter.getRemorqueIds()));
        String scope = byUsage
                ? (byTarget ? "Sélection spécifique et usages spécifiques" : "Usages spécifiques")
                : (byTarget ? "Sélection spécifique" : "Tous les véhicules et remorques");

        List<ActivityReference> references = new ArrayList<>();
        if (byTarget) {
            for (Vehicule vehicule : vehicules) {
                references.add(ActivityReference.of(ActivityRecordType.VEHICULE, vehicule.getId(),
                        value(vehicule.getImmatriculation(), "Véhicule sans immatriculation")));
            }
            for (Remorque remorque : remorques) {
                references.add(ActivityReference.of(ActivityRecordType.REMORQUE, remorque.getId(),
                        value(remorque.getImmatriculation(), "Remorque sans immatriculation")));
            }
        }
        if (byUsage) {
            Set<Long> requestedUsages = new HashSet<>(filter.getUsageIds());
            Map<Long, ActivityReference> usages = new LinkedHashMap<>();
            Stream.concat(vehicules.stream().map(Vehicule::getUsage), remorques.stream().map(Remorque::getUsage))
                    .filter(usage -> usage != null && requestedUsages.contains(usage.getId()))
                    .forEach(usage -> usages.computeIfAbsent(usage.getId(), id -> ActivityReference.of(
                            ActivityRecordType.USAGE, id, value(usage.getLibelle(), value(usage.getCode(), "Usage")))));
            references.addAll(usages.values());
        }
        return new ActivityCommand(agenceId, ActivityModule.PRODUCTION, ActivityAction.OPENED,
                "PDF du devis généré", "QUOTE_PDF_GENERATED", ContractActivity.reference(contrat), references,
                List.of(new ActivityChange("Périmètre du devis - Sélection", null, scope),
                        new ActivityChange("Périmètre du devis - Véhicules inclus", null, String.valueOf(vehicules.size())),
                        new ActivityChange("Périmètre du devis - Remorques incluses", null, String.valueOf(remorques.size()))));
    }

    private static boolean hasIds(List<Long> ids) {
        return ids != null && !ids.isEmpty();
    }

    private void writeHeader(Document document) throws Exception {
        PdfFont bold = PdfFontFactory.createFont(StandardFonts.HELVETICA_BOLD);
        Table titleTable = new Table(new float[]{1})
                .setWidth(UnitValue.createPercentValue(62))
                .setHorizontalAlignment(HorizontalAlignment.CENTER);
        titleTable.addCell(new Cell()
                .add(new Paragraph("PROPOSITION D'ASSURANCE\nFLOTTE AUTOMOBILE")
                        .setFont(bold)
                        .setFontSize(13)
                        .setTextAlignment(TextAlignment.CENTER)
                        .setFontColor(ACCENT))
                .setBackgroundColor(TITLE_BG)
                .setBorder(new SolidBorder(ACCENT, 1.3f))
                .setPaddingTop(6)
                .setPaddingBottom(6));
        document.add(titleTable);
        document.add(new Paragraph(" ").setMarginBottom(6));
    }

    private void writeContext(Document document, Contrat contrat) {
        String insured = resolveAssure(contrat);
        String clientAddress = resolveAddress(contrat);
        String devisNumber = value(contrat.getNumeroDevis(), value(contrat.getNumeroPolice(), "DEV-" + contrat.getId()));
        String agencyCity = contrat.getAgence() == null ? "" : value(contrat.getAgence().getVille(), "");
        String cityAndDate = (agencyCity.isBlank() ? "" : agencyCity + " le ")
                + formatDate(LocalDate.now(ZoneId.of("Africa/Casablanca")));

        Table infoHeader = new Table(new float[]{6, 4}).setWidth(UnitValue.createPercentValue(100));
        Cell insuredCell = new Cell()
                .add(new Paragraph().add(new Text("Assuré : ").setBold().setFontColor(ACCENT)).add(safe(insured)).setFontSize(10))
                .add(new Paragraph().add(new Text("Adresse : ").setBold().setFontColor(ACCENT)).add(safe(clientAddress)).setFontSize(10))
                .setBorder(new SolidBorder(SOFT_BORDER, 0.9f))
                .setPadding(6);
        infoHeader.addCell(insuredCell);
        infoHeader.addCell(new Cell()
                .add(new Paragraph("Devis N° " + safe(devisNumber)).setBold().setFontSize(10).setFontColor(ACCENT))
                .add(new Paragraph(safe(cityAndDate)).setFontSize(10))
                .setTextAlignment(TextAlignment.RIGHT)
                .setBorder(new SolidBorder(SOFT_BORDER, 0.9f))
                .setPadding(6));
        document.add(infoHeader);
        document.add(new Paragraph(" ").setMarginBottom(3));

        Table introBox = new Table(new float[]{1}).setWidth(UnitValue.createPercentValue(100));
        introBox.addCell(new Cell()
                .add(new Paragraph("Messieurs,").setBold().setFontSize(10))
                .add(new Paragraph("Nous avons l'honneur de vous communiquer ci-dessous notre proposition d'assurance automobile, correspondante à votre parc automobile, et ce pour la période :")
                        .setBold().setFontSize(10))
                .add(new Paragraph("Du " + formatDate(contrat.getDateEffet()) + "  Au " + formatDate(contrat.getDateEcheance()))
                        .setBold().setFontSize(10).setFontColor(ACCENT))
                .setBackgroundColor(SOFT_BG)
                .setBorder(new SolidBorder(SOFT_BORDER, 0.9f))
                .setPadding(6));
        document.add(introBox);
        document.add(new Paragraph(" ").setMarginBottom(3));
        document.add(new Paragraph("I. Le tarif").setBold().setFontSize(11));
        document.add(new Paragraph(" ").setMarginBottom(2));
    }

    private Table buildTarif(
            Document document,
            PdfFont normal,
            PdfFont bold,
            List<Vehicule> vehicules,
            Map<Long, List<ContratGarantie>> garantiesByVehicule,
            Map<Long, BigDecimal> totalAmountByVehicule,
            Map<Long, Set<String>> assistanceProductsByVehicule,
            List<String> garantieCodes,
            boolean hasDcCapitalColumn,
            List<Remorque> remorques,
            Map<Long, List<ContratGarantie>> garantiesByRemorque,
            Map<Long, BigDecimal> totalAmountByRemorque
    ) {
        List<String> codes = garantieCodes.isEmpty() ? List.of("-") : garantieCodes;
        boolean showInsuredSeats = vehicules.stream().anyMatch(this::isSchoolTransportVehicle);
        boolean showPfOrPtc = vehicules.stream().anyMatch(vehicule -> !pfOrPtc(vehicule).isBlank())
                || remorques.stream().anyMatch(remorque -> !safe(remorque.getPtc()).isBlank());
        boolean showEnergy = vehicules.stream()
                .map(Vehicule::getCarburant)
                .anyMatch(carburant -> carburant != null && !carburant.isBlank());
        int valuesColumnsCount = hasDcCapitalColumn ? 4 : 3;
        int guaranteeColumnsCount = Math.max(1, codes.size());
        BigDecimal grandTotal = Stream.concat(
                vehicules.stream().map(vehicle -> totalAmountByVehicule.getOrDefault(vehicle.getId(), BigDecimal.ZERO)),
                remorques.stream().map(trailer -> totalAmountByRemorque.getOrDefault(trailer.getId(), BigDecimal.ZERO)))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        List<TariffColumn> columns = tariffColumns(normal, bold, vehicules, remorques, garantiesByVehicule,
                garantiesByRemorque, assistanceProductsByVehicule, codes, showPfOrPtc, showInsuredSeats,
                showEnergy, hasDcCapitalColumn, totalAmountByVehicule, totalAmountByRemorque, grandTotal);
        int totalColumns = columns.size();
        float horizontalMargins = document.getLeftMargin() + document.getRightMargin();
        FleetTariffPdfLayout.Fit fit = FleetTariffPdfLayout.fit(TARIFF_FONT_SIZE, horizontalMargins,
                size -> minimumTariffWidth(columns, (float) size, 0));
        document.getPdfDocument().setDefaultPageSize(fit.pageSize());
        float availableWidth = fit.pageSize().getWidth() - horizontalMargins;
        float amountBoost = codes.contains("ASSISTANCE") && fit.pageSize().getWidth() == PageSize.A4.rotate().getWidth()
                && minimumTariffWidth(columns, fit.fontSize(), FleetTariffPdfLayout.AMOUNT_BOOST) <= availableWidth
                ? FleetTariffPdfLayout.AMOUNT_BOOST : 0;

        Table table = new Table(UnitValue.createPointArray(tariffColumnWidths(columns, availableWidth, fit.fontSize(), amountBoost)))
                .setWidth(availableWidth).setFixedLayout();
        Consumer<Cell> header = cell -> table.addHeaderCell(cell.setFontSize(fit.fontSize()));
        Consumer<Cell> body = cell -> table.addCell(cell.setFontSize(fit.fontSize())
                .setVerticalAlignment(VerticalAlignment.MIDDLE));
        Consumer<Cell> insuredValue = cell -> table.addCell(cell
                .setFontSize(fit.fontSize() + FleetTariffPdfLayout.INSURED_VALUE_EXTRA + amountBoost)
                .setTextAlignment(TextAlignment.CENTER)
                .setVerticalAlignment(VerticalAlignment.MIDDLE));
        Consumer<Cell> total = cell -> table.addCell(cell
                .setFontSize(fit.fontSize() + FleetTariffPdfLayout.TOTAL_EXTRA + amountBoost)
                .setVerticalAlignment(VerticalAlignment.MIDDLE));
        header.accept(headerCell("Usage", 2, 1));
        header.accept(headerCell("Marque", 2, 1));
        header.accept(headerCell("N°\nd'immatric", 2, 1));
        header.accept(headerCell("Date de\nMC", 2, 1));
        if (showPfOrPtc) {
            header.accept(headerCell("PF/PTC", 2, 1));
        }
        if (showInsuredSeats) {
            header.accept(stackedHeaderCell("Nbre", "Places", 2, 1));
        }
        if (showEnergy) {
            header.accept(headerCell(FleetTariffPdfLayout.ENERGY_HEADER, 2, 1));
        }
        header.accept(headerCell("VALEURS", 1, valuesColumnsCount));
        header.accept(headerCell("GARANTIES ASSURÉES", 1, guaranteeColumnsCount).setBackgroundColor(GUARANTEE_GROUP_BG));
        header.accept(headerCell("Montant total", 2, 1));

        header.accept(headerCell("Valeur à\nNeuf", 1, 1));
        header.accept(headerCell("Valeur\nVénale", 1, 1));
        header.accept(headerCell("Valeur des\nglaces", 1, 1));
        if (hasDcCapitalColumn) {
            header.accept(headerCell("Capital\nDC", 1, 1));
        }
        for (String code : codes) {
            header.accept(guaranteeCodeHeaderCell(code));
        }

        for (int rowIndex = 0; rowIndex < vehicules.size(); rowIndex++) {
            Vehicule vehicule = vehicules.get(rowIndex);
            DeviceRgb rowBackground = rowIndex % 2 == 0 ? null : TABLE_ROW_ALT_BG;
            List<ContratGarantie> garanties = garantiesByVehicule.getOrDefault(vehicule.getId(), List.of());
            Map<String, List<ContratGarantie>> byCode = garanties.stream()
                    .filter(this::isSelectedGarantie)
                    .collect(Collectors.groupingBy(g -> g.getGarantie().getCode().toUpperCase(Locale.ROOT)));
            BigDecimal vehicleTotal = totalAmountByVehicule.getOrDefault(vehicule.getId(), BigDecimal.ZERO);

            body.accept(valueCell(usageLabel(vehicule), TextAlignment.LEFT, rowBackground));
            body.accept(valueCell(vehicule.getMarque() != null ? value(vehicule.getMarque().getLibelle(), "") : "", TextAlignment.LEFT, rowBackground));
            body.accept(valueCell(value(vehicule.getImmatriculation(), ""), TextAlignment.CENTER, rowBackground));
            body.accept(valueCell(formatDate(vehicule.getDatePremiereCirculation()), TextAlignment.CENTER, rowBackground));
            if (showPfOrPtc) {
                body.accept(valueCell(pfOrPtc(vehicule), TextAlignment.CENTER, rowBackground));
            }
            if (showInsuredSeats) {
                body.accept(valueCell(value(vehicule.getNombrePlaces(), ""), TextAlignment.CENTER, rowBackground));
            }
            if (showEnergy) {
                body.accept(valueCell(FleetTariffPdfLayout.energyLabel(vehicule.getCarburant()), TextAlignment.CENTER, rowBackground));
            }
            insuredValue.accept(amountCell(formatInsuredValueOrEmpty(vehicule.getValeurNeuf()), rowBackground, normal));
            insuredValue.accept(amountCell(formatInsuredValueOrEmpty(vehicule.getValeurVenale()), rowBackground, normal));
            insuredValue.accept(amountCell(formatInsuredValueOrEmpty(vehicule.getValeurGlace()), rowBackground, normal));
            if (hasDcCapitalColumn) {
                insuredValue.accept(amountCell(formatInsuredValueOrEmpty(capitalFor(byCode.get("DC"))), rowBackground, normal));
            }

            for (String code : codes) {
                if ("-".equals(code)) {
                    body.accept(valueCell("-", TextAlignment.CENTER, rowBackground));
                    continue;
                }
                if ("ASSISTANCE".equals(code)) {
                    Set<String> productNames = assistanceProductsByVehicule.get(vehicule.getId());
                    String text = productNames == null || productNames.isEmpty() ? "" : String.join(" / ", productNames);
                    table.addCell(valueCell(text, TextAlignment.CENTER, text.isBlank() ? rowBackground : ASSISTANCE_VALUE_BG)
                            .setFontSize(FleetTariffPdfLayout.fontSize(fit.fontSize(), FleetTariffPdfLayout.ASSISTANCE_PRODUCT_EXTRA))
                            .setVerticalAlignment(VerticalAlignment.MIDDLE));
                    continue;
                }
                List<ContratGarantie> guaranteeDetails = byCode.get(code);
                boolean selected = guaranteeDetails != null && !guaranteeDetails.isEmpty();
                body.accept(guaranteeStateCell(selected ? markerFor(code, guaranteeDetails) : "", rowBackground));
            }
            total.accept(amountCell(formatPremiumAmount(vehicleTotal), rowBackground, normal));
        }

        for (int index = 0; index < remorques.size(); index++) {
            Remorque remorque = remorques.get(index);
            DeviceRgb background = (vehicules.size() + index) % 2 == 0 ? null : TABLE_ROW_ALT_BG;
            Map<String, List<ContratGarantie>> byCode = garantiesByRemorque.getOrDefault(remorque.getId(), List.of())
                    .stream().filter(this::isSelectedGarantie)
                    .collect(Collectors.groupingBy(g -> g.getGarantie().getCode().toUpperCase(Locale.ROOT)));
            body.accept(valueCell(trailerUsageLabel(remorque), TextAlignment.LEFT, background));
            body.accept(valueCell(remorque.getMarque() == null ? "" : safe(remorque.getMarque().getLibelle()), TextAlignment.LEFT, background));
            body.accept(valueCell(safe(remorque.getImmatriculation()), TextAlignment.CENTER, background));
            body.accept(valueCell(formatDate(remorque.getDateMiseEnCirculation()), TextAlignment.CENTER, background));
            if (showPfOrPtc) {
                body.accept(valueCell(safe(remorque.getPtc()), TextAlignment.CENTER, background));
            }
            if (showInsuredSeats) {
                body.accept(valueCell("", TextAlignment.CENTER, background));
            }
            if (showEnergy) {
                body.accept(valueCell("", TextAlignment.CENTER, background));
            }
            body.accept(new Cell(1, 3)
                    .add(new Paragraph("Valeur assurée : ").add(new Text(unbrokenAmount(formatInsuredValueOrEmpty(remorque.getValeurAssuree())))
                            .setFontSize(fit.fontSize() + FleetTariffPdfLayout.INSURED_VALUE_EXTRA + amountBoost)))
                    .setTextAlignment(TextAlignment.CENTER)
                    .setBorder(new SolidBorder(TABLE_BORDER, 1)).setPadding(3)
                    .setBackgroundColor(background == null ? new DeviceRgb(255, 255, 255) : background));
            if (hasDcCapitalColumn) {
                insuredValue.accept(amountCell(formatInsuredValueOrEmpty(capitalFor(byCode.get("DC"))), background, normal));
            }
            for (String code : codes) {
                List<ContratGarantie> details = byCode.get(code);
                body.accept(guaranteeStateCell(details == null ? "" : markerFor(code, details), background));
            }
            BigDecimal amount = totalAmountByRemorque.getOrDefault(remorque.getId(), BigDecimal.ZERO);
            total.accept(amountCell(formatPremiumAmount(amount), background, normal));
        }
        body.accept(new Cell(1, totalColumns - 1).add(new Paragraph("TOTAL GENERAL").setBold())
                .setTextAlignment(TextAlignment.CENTER).setBorder(new SolidBorder(TABLE_BORDER, 1.2f)));
        total.accept(amountCell(formatPremiumAmount(grandTotal), null, bold));
        return table;
    }

    private List<TariffColumn> tariffColumns(
            PdfFont normal, PdfFont bold, List<Vehicule> vehicles, List<Remorque> trailers,
            Map<Long, List<ContratGarantie>> vehicleGuarantees, Map<Long, List<ContratGarantie>> trailerGuarantees,
            Map<Long, Set<String>> assistanceProducts, List<String> codes, boolean showPfOrPtc,
            boolean showInsuredSeats, boolean showEnergy, boolean hasDcCapitalColumn,
            Map<Long, BigDecimal> vehicleTotals, Map<Long, BigDecimal> trailerTotals, BigDecimal grandTotal
    ) {
        float usageWidth = (float) Stream.concat(vehicles.stream().map(this::usageLabel), trailers.stream().map(this::trailerUsageLabel))
                .flatMap(label -> Arrays.stream(label.split("\\s+")))
                .mapToDouble(word -> normal.getWidth(word, TARIFF_FONT_SIZE) + CELL_WIDTH_ALLOWANCE)
                .max().orElse(0);
        float plateWidth = (float) Stream.concat(vehicles.stream().map(Vehicule::getImmatriculation),
                        trailers.stream().map(Remorque::getImmatriculation))
                .mapToDouble(plate -> normal.getWidth(safe(plate), TARIFF_FONT_SIZE) + CELL_WIDTH_ALLOWANCE)
                .max().orElse(0);
        float brandWidth = (float) Stream.concat(vehicles.stream().map(Vehicule::getMarque), trailers.stream().map(Remorque::getMarque))
                .filter(java.util.Objects::nonNull)
                .flatMap(brand -> Arrays.stream(safe(brand.getLibelle()).split("\\s+")))
                .mapToDouble(word -> normal.getWidth(word, TARIFF_FONT_SIZE) + CELL_WIDTH_ALLOWANCE)
                .max().orElse(0);
        List<TariffColumn> columns = new ArrayList<>(List.of(
                new TariffColumn(Math.max(bold.getWidth("Usage", TARIFF_FONT_SIZE) + CELL_WIDTH_ALLOWANCE, usageWidth), 0.4f),
                new TariffColumn(Math.max(bold.getWidth("Marque", TARIFF_FONT_SIZE) + CELL_WIDTH_ALLOWANCE, brandWidth), 1.4f),
                new TariffColumn(Math.max(bold.getWidth("d'immatric", TARIFF_FONT_SIZE) + CELL_WIDTH_ALLOWANCE, plateWidth), 1.3f),
                new TariffColumn(normal.getWidth("00/00/0000", TARIFF_FONT_SIZE) + CELL_WIDTH_ALLOWANCE, 0.6f)));
        if (showPfOrPtc) columns.add(new TariffColumn(bold.getWidth("PF/PTC", TARIFF_FONT_SIZE) + CELL_WIDTH_ALLOWANCE, 0.4f));
        if (showInsuredSeats) columns.add(new TariffColumn(38f, 0.4f));
        if (showEnergy) {
            TariffColumn energy = new TariffColumn(
                    bold.getWidth(FleetTariffPdfLayout.ENERGY_HEADER, TARIFF_FONT_SIZE) + CELL_WIDTH_ALLOWANCE, 0.6f);
            vehicles.stream().map(vehicle -> safe(FleetTariffPdfLayout.energyLabel(vehicle.getCarburant())))
                    .flatMap(label -> Arrays.stream(label.split("\\s+")))
                    .forEach(word -> energy.measureText(normal, word));
            columns.add(energy);
        }

        TariffColumn newValue = new TariffColumn(42f, 0.8f, FleetTariffPdfLayout.INSURED_VALUE_EXTRA);
        TariffColumn marketValue = new TariffColumn(42f, 0.8f, FleetTariffPdfLayout.INSURED_VALUE_EXTRA);
        TariffColumn glassValue = new TariffColumn(50f, 0.8f, FleetTariffPdfLayout.INSURED_VALUE_EXTRA);
        TariffColumn dcCapital = new TariffColumn(37f, 0.8f, FleetTariffPdfLayout.INSURED_VALUE_EXTRA);
        TariffColumn total = new TariffColumn(44f, 0.9f, FleetTariffPdfLayout.TOTAL_EXTRA);
        columns.addAll(List.of(newValue, marketValue, glassValue));
        if (hasDcCapitalColumn) columns.add(dcCapital);
        for (Vehicule vehicle : vehicles) {
            newValue.measureAmount(normal, formatInsuredValueOrEmpty(vehicle.getValeurNeuf()));
            marketValue.measureAmount(normal, formatInsuredValueOrEmpty(vehicle.getValeurVenale()));
            glassValue.measureAmount(normal, formatInsuredValueOrEmpty(vehicle.getValeurGlace()));
        }
        List<List<ContratGarantie>> guaranteeGroups = Stream.concat(vehicleGuarantees.values().stream(),
                trailerGuarantees.values().stream()).toList();
        if (hasDcCapitalColumn) {
            for (List<ContratGarantie> group : guaranteeGroups) {
                List<ContratGarantie> selectedDc = group.stream().filter(this::isSelectedGarantie)
                        .filter(guarantee -> "DC".equalsIgnoreCase(guarantee.getGarantie().getCode())).toList();
                dcCapital.measureAmount(normal, formatInsuredValueOrEmpty(capitalFor(selectedDc)));
            }
        }
        if (!trailers.isEmpty()) {
            float colspanMinimum = newValue.minimum + marketValue.minimum + glassValue.minimum;
            float trailerWidth = normal.getWidth("Valeur assurée : ", TARIFF_FONT_SIZE)
                    + (float) trailers.stream().mapToDouble(trailer -> normal.getWidth(
                            unbrokenAmount(formatInsuredValueOrEmpty(trailer.getValeurAssuree())),
                            TARIFF_FONT_SIZE + FleetTariffPdfLayout.INSURED_VALUE_EXTRA
                                    + FleetTariffPdfLayout.AMOUNT_BOOST)).max().orElse(0);
            newValue.minimum += Math.max(0, trailerWidth + CELL_WIDTH_ALLOWANCE - colspanMinimum);
        }
        int guaranteesStart = columns.size();
        for (String code : codes) {
            float minimum = bold.getWidth(code, TARIFF_FONT_SIZE) + CELL_WIDTH_ALLOWANCE;
            if ("ASSISTANCE".equals(code)) {
                float productWidth = (float) assistanceProducts.values().stream().flatMap(Collection::stream)
                        .mapToDouble(name -> normal.getWidth(name, FleetTariffPdfLayout.fontSize(
                                TARIFF_FONT_SIZE, FleetTariffPdfLayout.ASSISTANCE_PRODUCT_EXTRA)) + CELL_WIDTH_ALLOWANCE)
                        .max().orElse(0);
                columns.add(new TariffColumn(Math.max(minimum, Math.min(104f, productWidth)), 0.45f));
                continue;
            }
            if ("DV".equals(code)) {
                for (List<ContratGarantie> group : guaranteeGroups) {
                    List<ContratGarantie> selectedDv = group.stream().filter(this::isSelectedGarantie)
                            .filter(guarantee -> "DV".equalsIgnoreCase(guarantee.getGarantie().getCode())).toList();
                    minimum = Math.max(minimum, bold.getWidth(markerFor(code, selectedDv), TARIFF_FONT_SIZE) + CELL_WIDTH_ALLOWANCE);
                }
            }
            columns.add(new TariffColumn(Math.max(16f, minimum), 0.15f));
        }
        float groupWidth = (float) columns.subList(guaranteesStart, columns.size()).stream()
                .mapToDouble(column -> column.width(TARIFF_FONT_SIZE)).sum();
        float groupMinimum = bold.getWidth("GARANTIES", TARIFF_FONT_SIZE) + CELL_WIDTH_ALLOWANCE;
        columns.get(guaranteesStart).minimum += Math.max(0, groupMinimum - groupWidth);
        Stream.concat(vehicleTotals.values().stream(), trailerTotals.values().stream())
                .forEach(amount -> total.measureAmount(normal, formatPremiumAmount(amount)));
        total.measureAmount(bold, formatPremiumAmount(grandTotal));
        columns.add(total);
        return columns;
    }

    private static float minimumTariffWidth(List<TariffColumn> columns, float fontSize, float boost) {
        return (float) columns.stream().mapToDouble(column -> column.width(fontSize, boost)).sum();
    }

    private static float[] tariffColumnWidths(List<TariffColumn> columns, float width, float fontSize, float boost) {
        float remainder = Math.max(0f, width - minimumTariffWidth(columns, fontSize, boost));
        float totalWeight = (float) columns.stream().mapToDouble(column -> column.weight).sum();
        float[] widths = new float[columns.size()];
        for (int i = 0; i < widths.length; i++) {
            TariffColumn column = columns.get(i);
            widths[i] = column.width(fontSize, boost) + remainder * column.weight / totalWeight;
        }
        return widths;
    }

    private static final class TariffColumn {
        private float minimum;
        private final float weight;
        private final float fontExtra;
        private float measuredText;

        private TariffColumn(float minimum, float weight) {
            this(minimum, weight, 0);
        }

        private TariffColumn(float minimum, float weight, float fontExtra) {
            this.minimum = minimum;
            this.weight = weight;
            this.fontExtra = fontExtra;
        }

        private void measureAmount(PdfFont font, String amount) {
            measureText(font, unbrokenAmount(amount));
        }

        private void measureText(PdfFont font, String text) {
            measuredText = Math.max(measuredText, font.getWidth(text, 1f));
        }

        private float width(float fontSize) {
            return width(fontSize, 0);
        }

        private float width(float fontSize, float boost) {
            float size = fontSize + fontExtra + (fontExtra > 0 ? boost : 0);
            return Math.max(minimum, measuredText * size + CELL_WIDTH_ALLOWANCE);
        }
    }

    private Cell amountCell(String text, DeviceRgb background, PdfFont font) {
        return styledValueCell(unbrokenAmount(text), TextAlignment.RIGHT, background).setFont(font);
    }

    private static String unbrokenAmount(String amount) {
        return amount.replace(' ', '\u00a0');
    }

    private String trailerUsageLabel(Remorque trailer) {
        return trailer.getUsage() == null ? "" : value(trailer.getUsage().getCode(), trailer.getUsage().getLibelle());
    }

    private void writeLegend(Document document, List<String> garantieCodes, Map<String, Integer> order, Map<String, String> labels) {
        if (garantieCodes.isEmpty() || order.isEmpty()) {
            return;
        }
        Paragraph legend = new Paragraph()
                .setFontSize(7)
                .setTextAlignment(TextAlignment.LEFT)
                .setMarginTop(3)
                .setMarginBottom(6);
        int count = 0;
        for (String code : garantieCodes) {
            if ("ASSISTANCE".equals(code)) {
                continue;
            }
            Integer index = order.get(code);
            if (index == null) {
                continue;
            }
            if (count > 0) {
                legend.add("   |   ");
            }
            legend.add(new Text(code));
            legend.add(new Text(String.valueOf(index)).setTextRise(2.8f).setFontSize(5.8f));
            legend.add(new Text(": " + value(labels.get(code), code)));
            count++;
        }
        if (count > 0) {
            document.add(legend);
        }
    }

    private boolean writeFranchises(
            Document document,
            List<ContratGarantie> garanties,
            List<String> garantieCodes,
            int sectionIndex
    ) {
        List<Usage> usages = garanties.stream()
                .map(this::garantieUsage)
                .filter(usage -> usage != null)
                .collect(Collectors.collectingAndThen(
                        Collectors.toMap(Usage::getId, usage -> usage, (a, b) -> a, LinkedHashMap::new),
                        map -> new ArrayList<>(map.values())
                ));
        usages.sort(Comparator.comparing(usage -> value(usage.getCode(), ""), String.CASE_INSENSITIVE_ORDER));

        List<String> codesWithFranchise = garantieCodes.stream()
                .filter(code -> !"RC".equals(code))
                .filter(code -> !"ASSISTANCE".equals(code))
                .filter(code -> usages.stream().anyMatch(usage -> !franchiseFor(usage, code, garanties).isBlank()))
                .toList();
        usages.removeIf(usage -> codesWithFranchise.stream()
                .noneMatch(code -> !franchiseFor(usage, code, garanties).isBlank()));
        if (usages.isEmpty() || codesWithFranchise.isEmpty()) {
            return false;
        }

        document.add(new Paragraph(toRoman(sectionIndex) + ". Les franchises")
                .setBold()
                .setFontSize(11)
                .setKeepWithNext(true));
        float availableWidth = document.getPdfDocument().getDefaultPageSize().getWidth()
                - document.getLeftMargin() - document.getRightMargin();
        float labelWidth = 64f;
        float usageWidth = 124f;
        int usagesPerTable = Math.max(1, (int) ((availableWidth - labelWidth) / usageWidth));
        for (int start = 0; start < usages.size(); start += usagesPerTable) {
            List<Usage> columns = usages.subList(start, Math.min(start + usagesPerTable, usages.size()));
            document.add(franchiseTable(columns, codesWithFranchise, garanties, labelWidth, usageWidth, availableWidth));
        }
        return true;
    }

    private Table franchiseTable(List<Usage> usages, List<String> codesWithFranchise,
            List<ContratGarantie> garanties, float labelWidth, float usageWidth, float availableWidth) {
        float[] widths = new float[1 + usages.size()];
        Arrays.fill(widths, usageWidth);
        widths[0] = labelWidth;
        Table table = new Table(UnitValue.createPercentArray(widths))
                .setWidth(UnitValue.createPointValue(Math.min(availableWidth, labelWidth + usageWidth * usages.size())))
                .setMarginBottom(8);
        table.addHeaderCell(headerCell("Garanties", 1, 1));
        for (Usage usage : usages) {
            String code = value(usage.getCode(), usage.getLibelle());
            table.addHeaderCell(headerCell("Usage " + code, 1, 1));
        }

        for (int rowIndex = 0; rowIndex < codesWithFranchise.size(); rowIndex++) {
            String code = codesWithFranchise.get(rowIndex);
            DeviceRgb rowBackground = rowIndex % 2 == 0 ? null : TABLE_ROW_ALT_BG;
            table.addCell(valueCell(code, TextAlignment.CENTER, rowBackground).setBold());
            for (Usage usage : usages) {
                String franchise = franchiseFor(usage, code, garanties);
                table.addCell(valueCell(franchise.isBlank() ? "-" : franchise, TextAlignment.CENTER, rowBackground));
            }
        }
        return table;
    }

    private void writeAssistances(Document document, List<AssistanceContrat> assistances, int sectionIndex) {
        Map<String, String> productsAndPrestations = new LinkedHashMap<>();
        for (AssistanceContrat assistance : assistances) {
            String product = assistanceProductName(assistance);
            if (product.isBlank()) {
                continue;
            }
            String prestations = assistance.getProduitAssistance() == null ? "" : safe(assistance.getProduitAssistance().getPrestations());
            productsAndPrestations.putIfAbsent(product, prestations.isBlank() ? "-" : prestations);
        }
        if (productsAndPrestations.isEmpty()) {
            return;
        }

        document.add(new Paragraph(toRoman(sectionIndex) + ". Les prestations d'assistance").setBold().setFontSize(11).setKeepWithNext(true));
        Table table = new Table(new float[]{2, 6}).setWidth(UnitValue.createPercentValue(100)).setKeepTogether(true);
        table.addCell(headerCell("Produit", 1, 1));
        table.addCell(headerCell("Prestations", 1, 1));
        int rowIndex = 0;
        for (Map.Entry<String, String> entry : productsAndPrestations.entrySet()) {
            DeviceRgb rowBackground = rowIndex % 2 == 0 ? null : TABLE_ROW_ALT_BG;
            table.addCell(valueCell(entry.getKey(), TextAlignment.LEFT, rowBackground).setKeepTogether(true));
            table.addCell(richTextCell(entry.getValue(), rowBackground).setKeepTogether(true));
            rowIndex++;
        }
        document.add(table);
    }

    private List<Vehicule> filterVehicules(Contrat contrat, DevisPdfFilterRequest filter) {
        List<Vehicule> vehicules = sortedVehicules(contrat.getVehicules() == null ? List.of() : contrat.getVehicules());
        if (filter == null) {
            return vehicules;
        }
        Set<Long> vehiculeIds = filter.getVehiculeIds() == null ? Set.of() : new HashSet<>(filter.getVehiculeIds());
        Set<Long> usageIds = filter.getUsageIds() == null ? Set.of() : new HashSet<>(filter.getUsageIds());
        boolean hasRemorqueFilter = filter.getRemorqueIds() != null && !filter.getRemorqueIds().isEmpty();
        if (vehiculeIds.isEmpty() && usageIds.isEmpty() && !hasRemorqueFilter) {
            return vehicules;
        }
        return vehicules.stream()
                .filter(vehicule -> vehiculeIds.contains(vehicule.getId())
                        || (vehicule.getUsage() != null && usageIds.contains(vehicule.getUsage().getId())))
                .toList();
    }

    private List<Vehicule> sortedVehicules(Collection<Vehicule> vehicules) {
        return vehicules.stream()
                .sorted(Comparator.comparing((Vehicule v) -> usageLabel(v), String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(v -> value(v.getImmatriculation(), ""), String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(Vehicule::getId, Comparator.nullsLast(Long::compareTo)))
                .toList();
    }

    private List<Remorque> filterRemorques(Contrat contrat, DevisPdfFilterRequest filter) {
        Set<Long> usageIds = filter == null || filter.getUsageIds() == null
                ? Set.of() : new HashSet<>(filter.getUsageIds());
        Set<Long> remorqueIds = filter == null || filter.getRemorqueIds() == null
                ? Set.of() : new HashSet<>(filter.getRemorqueIds());
        boolean filtered = !usageIds.isEmpty() || !remorqueIds.isEmpty()
                || (filter != null && filter.getVehiculeIds() != null && !filter.getVehiculeIds().isEmpty());
        return (contrat.getRemorques() == null ? List.<Remorque>of() : contrat.getRemorques()).stream()
                .filter(remorque -> !Boolean.FALSE.equals(remorque.getActif()))
                .filter(remorque -> !filtered || remorqueIds.contains(remorque.getId())
                        || (remorque.getUsage() != null && usageIds.contains(remorque.getUsage().getId())))
                .sorted(Comparator.comparing((Remorque remorque) -> remorque.getUsage() == null ? ""
                                : value(remorque.getUsage().getCode(), ""), String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(remorque -> safe(remorque.getImmatriculation()), String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(Remorque::getId, Comparator.nullsLast(Long::compareTo)))
                .toList();
    }

    private Map<Long, List<ContratGarantie>> garantiesByRemorque(Contrat contrat, List<Remorque> remorques) {
        Set<Long> ids = remorques.stream().map(Remorque::getId).collect(Collectors.toSet());
        Map<Long, List<ContratGarantie>> map = new LinkedHashMap<>();
        for (ContratGarantie garantie : contrat.getGaranties() == null ? List.<ContratGarantie>of() : contrat.getGaranties()) {
            if (garantie.getRemorque() != null && ids.contains(garantie.getRemorque().getId())) {
                map.computeIfAbsent(garantie.getRemorque().getId(), ignored -> new ArrayList<>()).add(garantie);
            }
        }
        return map;
    }

    private Map<Long, BigDecimal> totalAmountByRemorque(Contrat contrat, List<Remorque> remorques,
            Map<Long, List<ContratGarantie>> garantiesByRemorque) {
        if (remorques.isEmpty()) {
            return Map.of();
        }
        List<ContratGarantie> garanties = garantiesByRemorque.values().stream().flatMap(Collection::stream).toList();
        List<QuittanceResponse.TargetSummary> summaries = elementFacturableCibleService.calculer(
                contrat, garanties, List.of(), remorques);
        Map<Long, BigDecimal> totals = new LinkedHashMap<>();
        for (QuittanceResponse.TargetSummary summary : summaries) {
            Integer index = summary.getRemorqueIndex();
            if (index != null && index >= 0 && index < remorques.size()) {
                totals.put(remorques.get(index).getId(), nullToZero(summary.getPrimeTotale()));
            }
        }
        return totals;
    }

    private Map<Long, List<ContratGarantie>> garantiesByVehicule(Contrat contrat, List<Vehicule> vehicules) {
        Set<Long> vehiculeIds = vehicules.stream().map(Vehicule::getId).collect(Collectors.toSet());
        Map<Long, List<ContratGarantie>> map = new LinkedHashMap<>();
        for (ContratGarantie garantie : contrat.getGaranties() == null ? List.<ContratGarantie>of() : contrat.getGaranties()) {
            if (garantie.getVehicule() == null || !vehiculeIds.contains(garantie.getVehicule().getId())) {
                continue;
            }
            map.computeIfAbsent(garantie.getVehicule().getId(), ignored -> new ArrayList<>()).add(garantie);
        }
        return map;
    }

    private List<String> garantieCodes(Contrat contrat, List<Vehicule> vehicules, List<Remorque> remorques,
            List<AssistanceContrat> assistances) {
        Set<Long> vehiculeIds = vehicules.stream().map(Vehicule::getId).collect(Collectors.toSet());
        Set<Long> remorqueIds = remorques.stream().map(Remorque::getId).collect(Collectors.toSet());
        Set<String> codes = new LinkedHashSet<>();
        for (ContratGarantie garantie : contrat.getGaranties() == null ? List.<ContratGarantie>of() : contrat.getGaranties()) {
            if (garantie.getGarantie() == null || garantie.getGarantie().getCode() == null) {
                continue;
            }
            if (garantie.getVehicule() != null && !vehiculeIds.contains(garantie.getVehicule().getId())) {
                continue;
            }
            if (garantie.getRemorque() != null && !remorqueIds.contains(garantie.getRemorque().getId())) {
                continue;
            }
            if (isSelectedGarantie(garantie)) {
                codes.add(garantie.getGarantie().getCode().toUpperCase(Locale.ROOT));
            }
        }
        boolean hasRc = codes.remove("RC");
        List<String> ordered = new ArrayList<>();
        if (hasRc) {
            ordered.add("RC");
        }
        ordered.addAll(codes);
        if (!assistances.isEmpty()) {
            ordered.add("ASSISTANCE");
        }
        return ordered;
    }

    private Map<String, String> garantieLabels(Contrat contrat) {
        Map<String, String> labels = new LinkedHashMap<>();
        for (ContratGarantie garantie : contrat.getGaranties() == null ? List.<ContratGarantie>of() : contrat.getGaranties()) {
            if (garantie.getGarantie() != null && garantie.getGarantie().getCode() != null) {
                labels.putIfAbsent(garantie.getGarantie().getCode().toUpperCase(Locale.ROOT), safe(garantie.getGarantie().getLibelle()));
            }
        }
        labels.putIfAbsent("ASSISTANCE", "Assistance");
        return labels;
    }

    private Map<String, Integer> garantieOrder(List<String> garantieCodes) {
        Map<String, Integer> order = new LinkedHashMap<>();
        int index = 1;
        for (String code : garantieCodes) {
            if (!"ASSISTANCE".equals(code)) {
                order.put(code, index++);
            }
        }
        return order;
    }

    private List<AssistanceContrat> activeAssistancesFor(Contrat contrat, List<Vehicule> vehicules) {
        Set<Long> vehiculeIds = vehicules.stream().map(Vehicule::getId).collect(Collectors.toSet());
        return (contrat.getAssistances() == null ? List.<AssistanceContrat>of() : contrat.getAssistances()).stream()
                .filter(assistance -> Boolean.TRUE.equals(assistance.getActif()))
                .filter(assistance -> assistance.getVehicule() != null && vehiculeIds.contains(assistance.getVehicule().getId()))
                .toList();
    }

    private Map<Long, BigDecimal> assistanceAmountByVehicule(List<AssistanceContrat> assistances) {
        Map<Long, BigDecimal> amounts = new LinkedHashMap<>();
        for (AssistanceContrat assistance : assistances) {
            if (assistance.getVehicule() == null) {
                continue;
            }
            amounts.merge(assistance.getVehicule().getId(), nullToZero(assistance.getPrimeTotale()), BigDecimal::add);
        }
        return amounts;
    }

    private Map<Long, BigDecimal> totalAmountByVehicule(
            Contrat contrat,
            List<Vehicule> vehicules,
            Map<Long, List<ContratGarantie>> garantiesByVehicule,
            Map<Long, BigDecimal> assistanceAmountByVehicule
    ) {
        List<ContratGarantie> garanties = garantiesByVehicule.values().stream()
                .flatMap(Collection::stream)
                .toList();
        List<QuittanceResponse.TargetSummary> summaries = elementFacturableCibleService.calculer(
                contrat,
                garanties,
                vehicules,
                List.of()
        );
        Map<Long, BigDecimal> totals = new LinkedHashMap<>();
        for (QuittanceResponse.TargetSummary summary : summaries) {
            Integer index = summary.getVehiculeIndex();
            if (index == null || index < 0 || index >= vehicules.size()) {
                continue;
            }
            Vehicule vehicule = vehicules.get(index);
            totals.put(vehicule.getId(), nullToZero(summary.getPrimeTotale()));
        }
        for (Vehicule vehicule : vehicules) {
            totals.merge(
                    vehicule.getId(),
                    assistanceAmountByVehicule.getOrDefault(vehicule.getId(), BigDecimal.ZERO),
                    BigDecimal::add
            );
        }
        return totals;
    }

    private Map<Long, Set<String>> assistanceProductsByVehicule(List<AssistanceContrat> assistances) {
        Map<Long, Set<String>> products = new LinkedHashMap<>();
        for (AssistanceContrat assistance : assistances) {
            if (assistance.getVehicule() == null) {
                continue;
            }
            String product = assistanceProductName(assistance);
            if (!product.isBlank()) {
                products.computeIfAbsent(assistance.getVehicule().getId(), ignored -> new LinkedHashSet<>()).add(product);
            }
        }
        return products;
    }

    private boolean isSelectedGarantie(ContratGarantie garantie) {
        if (garantie.getGarantie() == null || garantie.getGarantie().getCode() == null) {
            return false;
        }
        if ("RC".equalsIgnoreCase(garantie.getGarantie().getCode())) {
            return true;
        }
        return nullToZero(garantie.getPrime()).compareTo(BigDecimal.ZERO) != 0
                || nullToZero(garantie.getCapital()).compareTo(BigDecimal.ZERO) != 0
                || nullToZero(garantie.getTaux()).compareTo(BigDecimal.ZERO) != 0
                || nullToZero(garantie.getTauxFranchise()).compareTo(BigDecimal.ZERO) != 0
                || nullToZero(garantie.getFranchiseMinimale()).compareTo(BigDecimal.ZERO) != 0;
    }

    private Usage garantieUsage(ContratGarantie garantie) {
        return garantie.getVehicule() != null ? garantie.getVehicule().getUsage()
                : garantie.getRemorque() != null ? garantie.getRemorque().getUsage() : null;
    }

    private String franchiseFor(Usage usage, String code, List<ContratGarantie> garanties) {
        return garanties.stream()
                .filter(garantie -> sameUsage(usage, garantieUsage(garantie)))
                .filter(garantie -> garantie.getGarantie() != null && code.equalsIgnoreCase(garantie.getGarantie().getCode()))
                .map(this::franchiseText)
                .filter(value -> !value.isBlank())
                .distinct()
                .collect(Collectors.joining("\n"));
    }

    private String franchiseText(ContratGarantie garantie) {
        BigDecimal taux = nullToZero(garantie.getTauxFranchise());
        BigDecimal min = nullToZero(garantie.getFranchiseMinimale());
        if (taux.compareTo(BigDecimal.ZERO) == 0 && min.compareTo(BigDecimal.ZERO) == 0) {
            return "";
        }
        if (taux.compareTo(BigDecimal.ZERO) > 0 && min.compareTo(BigDecimal.ZERO) == 0) {
            return formatPercent(taux);
        }
        String minimum = formatMoney(min).replace(' ', '\u00a0') + "\u00a0DH";
        if (taux.compareTo(BigDecimal.ZERO) == 0) {
            return minimum;
        }
        return formatPercent(taux) + " avec minimum " + minimum;
    }

    private String markerFor(String code, List<ContratGarantie> garanties) {
        if ("DV".equals(code)) {
            return garanties.stream()
                    .map(ContratGarantie::getTauxFranchise)
                    .filter(value -> value != null && value.compareTo(BigDecimal.ZERO) > 0)
                    .findFirst()
                    .map(value -> "FR" + formatPercent(value))
                    .orElse("X");
        }
        return "X";
    }

    private BigDecimal capitalFor(List<ContratGarantie> garanties) {
        if (garanties == null || garanties.isEmpty()) {
            return BigDecimal.ZERO;
        }
        return garanties.stream()
                .map(ContratGarantie::getCapital)
                .filter(value -> value != null && value.compareTo(BigDecimal.ZERO) > 0)
                .findFirst()
                .orElse(nullToZero(garanties.get(0).getCapital()));
    }

    private String resolveAssure(Contrat contrat) {
        Client client = resolveClient(contrat);
        return client == null ? "-" : clientLabel(client);
    }

    private String resolveAddress(Contrat contrat) {
        Client client = resolveClient(contrat);
        if (client == null) {
            return "-";
        }
        String address = value(client.getAdresse(), "");
        String city = value(client.getVilleResidence(), "");
        if (!address.isBlank() && !city.isBlank()) {
            return address + ", " + city;
        }
        return !address.isBlank() ? address : value(city, "-");
    }

    private Client resolveClient(Contrat contrat) {
        return contrat.getClients() == null ? null : contrat.getClients().stream()
                .filter(link -> link.getRole() == RoleClientContrat.SOUSCRIPTEUR)
                .map(ContratClient::getClient)
                .findFirst()
                .orElse(null);
    }

    private String clientLabel(Client client) {
        if (client.getRaisonSociale() != null && !client.getRaisonSociale().isBlank()) {
            return client.getRaisonSociale();
        }
        String fullName = (value(client.getNom(), "") + " " + value(client.getPrenom(), "")).trim();
        if (!fullName.isBlank()) {
            return fullName;
        }
        return value(client.getRc(), value(client.getCin(), ""));
    }

    private String usageLabel(Vehicule vehicule) {
        return vehicule == null ? "" : usageLabel(vehicule.getContrat(), vehicule.getUsage());
    }

    private boolean isSchoolTransportVehicle(Vehicule vehicule) {
        if (vehicule == null || vehicule.getUsage() == null) {
            return false;
        }
        String code = normalizeUsage(vehicule.getUsage().getCode());
        String label = normalizeUsage(vehicule.getUsage().getLibelle());
        return Set.of("TRSECOLIERS", "TRSDECOLIERS").contains(code)
                || "TRANSPORTDECOLIERS".equals(label);
    }

    private String normalizeUsage(String rawValue) {
        return Normalizer.normalize(value(rawValue, ""), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replaceAll("[^A-Za-z0-9]", "")
                .toUpperCase(Locale.ROOT);
    }

    private String usageLabel(Contrat contrat, Usage usage) {
        if (usage == null) {
            return "";
        }
        String code = value(usage.getCode(), "");
        if (!code.isBlank() && isLocationCategory(contrat)) {
            return "LOCATION - " + code;
        }
        return value(code, usage.getLibelle());
    }

    private boolean isLocationCategory(Contrat contrat) {
        Client client = contrat == null ? null : resolveClient(contrat);
        if (client == null || client.getCategorieClient() == null) {
            return false;
        }
        return "LOCATION".equalsIgnoreCase(value(client.getCategorieClient().getCode(), ""));
    }

    private String pfOrPtc(Vehicule vehicule) {
        if (vehicule == null) {
            return "";
        }
        if (vehicule.getUsage() != null && Boolean.TRUE.equals(vehicule.getUsage().getByPtc())) {
            return value(vehicule.getPtc(), "");
        }
        if (vehicule.getUsage() != null && Boolean.TRUE.equals(vehicule.getUsage().getBySousClasse())) {
            return value(vehicule.getSousClasse(), "");
        }
        if (vehicule.getPtc() != null && !vehicule.getPtc().isBlank()) {
            return vehicule.getPtc();
        }
        if (vehicule.getSousClasse() != null && !vehicule.getSousClasse().isBlank()) {
            return vehicule.getSousClasse();
        }
        return value(vehicule.getPuissanceFiscale(), "");
    }

    private String assistanceProductName(AssistanceContrat assistance) {
        if (assistance == null) {
            return "";
        }
        if (assistance.getProduit() != null && !assistance.getProduit().isBlank()) {
            return assistance.getProduit();
        }
        return assistance.getProduitAssistance() == null ? "" : value(assistance.getProduitAssistance().getLibelle(), "");
    }

    private Cell headerCell(String text, int rowSpan, int colSpan) {
        return new Cell(rowSpan, colSpan)
                .add(new Paragraph(safe(text)).setBold())
                .setTextAlignment(TextAlignment.CENTER)
                .setFontSize(8.5f)
                .setBackgroundColor(TABLE_HEADER_BG)
                .setBorder(new SolidBorder(TABLE_BORDER, 1))
                .setPadding(3);
    }

    private Cell stackedHeaderCell(String firstLine, String secondLine, int rowSpan, int colSpan) {
        return new Cell(rowSpan, colSpan)
                .add(new Paragraph(safe(firstLine)).setBold().setMargin(0))
                .add(new Paragraph(safe(secondLine)).setBold().setMargin(0))
                .setTextAlignment(TextAlignment.CENTER)
                .setVerticalAlignment(VerticalAlignment.MIDDLE)
                .setFontSize(8.5f)
                .setBackgroundColor(TABLE_HEADER_BG)
                .setBorder(new SolidBorder(TABLE_BORDER, 1))
                .setPadding(3);
    }

    private Cell guaranteeCodeHeaderCell(String code) {
        Cell cell = new Cell()
                .add(new Paragraph(safe(code)).setBold())
                .setTextAlignment(TextAlignment.CENTER)
                .setFontSize(8.5f)
                .setBorder(new SolidBorder(TABLE_BORDER, 1))
                .setPadding(3);
        cell.setBackgroundColor("ASSISTANCE".equalsIgnoreCase(code) ? ASSISTANCE_BG : GUARANTEE_HEADER_BG);
        return cell;
    }

    private Cell guaranteeStateCell(String text, DeviceRgb rowBackground) {
        boolean selected = text != null && !text.isBlank();
        Cell cell = valueCell(text == null ? "" : text, TextAlignment.CENTER, rowBackground);
        if (selected) {
            cell.setBold();
            cell.setBackgroundColor(SELECTED_BG);
        }
        return cell;
    }

    private Cell valueCell(String text, TextAlignment alignment, DeviceRgb backgroundColor) {
        return styledValueCell(safe(text), alignment, backgroundColor);
    }

    private Cell styledValueCell(String text, TextAlignment alignment, DeviceRgb backgroundColor) {
        Cell cell = new Cell()
                .add(new Paragraph(text))
                .setFontSize(8.5f)
                .setTextAlignment(alignment)
                .setBorder(new SolidBorder(TABLE_BORDER, 1))
                .setPadding(3);
        if (backgroundColor != null) {
            cell.setBackgroundColor(backgroundColor);
        }
        return cell;
    }

    private Cell richTextCell(String text, DeviceRgb backgroundColor) {
        Cell cell = new Cell()
                .setFontSize(8.5f)
                .setTextAlignment(TextAlignment.LEFT)
                .setBorder(new SolidBorder(TABLE_BORDER, 1))
                .setPadding(3);
        richTextPdfRenderer.addTo(cell, text);
        if (backgroundColor != null) {
            cell.setBackgroundColor(backgroundColor);
        }
        return cell;
    }

    private boolean sameUsage(Usage left, Usage right) {
        return left != null && right != null && left.getId() != null && left.getId().equals(right.getId());
    }

    private BigDecimal nullToZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static String value(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    private static String formatDate(LocalDate date) {
        return date == null ? "" : date.format(DATE_FORMAT);
    }

    private static String formatMoneyOrEmpty(BigDecimal value) {
        return value == null || value.compareTo(BigDecimal.ZERO) == 0 ? "" : formatMoney(value);
    }

    private static String formatInsuredValueOrEmpty(BigDecimal value) {
        if (value == null || value.compareTo(BigDecimal.ZERO) == 0) {
            return "";
        }
        DecimalFormat format = decimalFormat();
        format.applyPattern("#,##0.00");
        return format.format(value);
    }

    private static String formatMoney(BigDecimal value) {
        DecimalFormat format = decimalFormat();
        return format.format(value == null ? BigDecimal.ZERO : value);
    }

    private static String formatPremiumAmount(BigDecimal value) {
        DecimalFormat format = decimalFormat();
        format.applyPattern("#,##0.00");
        return format.format(value == null ? BigDecimal.ZERO : value);
    }

    private static String formatPercent(BigDecimal value) {
        return formatMoney(value) + "%";
    }

    private static DecimalFormat decimalFormat() {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.FRANCE);
        symbols.setGroupingSeparator(' ');
        symbols.setDecimalSeparator(',');
        return new DecimalFormat("#,##0.##", symbols);
    }

    private static String toRoman(int number) {
        return switch (number) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            default -> String.valueOf(number);
        };
    }

    private static String safe(String text) {
        String clean = (text == null ? "" : text)
                .replace('\u00A0', ' ')
                .replace('\u2007', ' ')
                .replace('\u2009', ' ')
                .replace('\u202F', ' ')
                .replace('’', '\'')
                .replace('‘', '\'')
                .replace('“', '"')
                .replace('”', '"')
                .replace('–', '-')
                .replace('—', '-')
                .replace('−', '-')
                .replace("œ", "oe")
                .replace("Œ", "OE")
                .trim();
        return clean
                .replaceAll("[\\p{Cntrl}&&[^\r\n\t]]", " ")
                .replaceAll("[^\\u0020-\\u00FF]", " ")
                .trim();
    }
}
