package com.assurance.service;

import com.assurance.activity.ActivityRecordType;
import com.assurance.activity.ActivityReference;
import com.assurance.activity.BusinessActivityRecorder;
import com.assurance.activity.ContractActivity;

import com.assurance.dto.response.ClientResponse;
import com.assurance.dto.response.ContratResponse;
import com.assurance.dto.response.AssistanceContratResponse;
import com.assurance.dto.response.QuittanceResponse;
import com.assurance.enums.TypeContrat;
import com.assurance.exception.BadRequestException;
import com.itextpdf.io.font.constants.StandardFonts;
import com.itextpdf.kernel.colors.DeviceRgb;
import com.itextpdf.kernel.font.PdfFontFactory;
import com.itextpdf.kernel.font.PdfFont;
import com.itextpdf.kernel.geom.PageSize;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.borders.SolidBorder;
import com.itextpdf.layout.element.Cell;
import com.itextpdf.layout.element.AreaBreak;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.element.Table;
import com.itextpdf.layout.property.AreaBreakType;
import com.itextpdf.layout.element.Text;
import com.itextpdf.layout.property.HorizontalAlignment;
import com.itextpdf.layout.property.TextAlignment;
import com.itextpdf.layout.property.UnitValue;
import com.itextpdf.layout.property.Property;
import com.itextpdf.layout.splitting.ISplitCharacters;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class FlottePolicePdfService {

    private static final DeviceRgb INK = new DeviceRgb(15, 23, 42);
    private static final DeviceRgb ACCENT = new DeviceRgb(28, 55, 92);
    private static final DeviceRgb BORDER = new DeviceRgb(51, 65, 85);
    private static final DeviceRgb SOFT_BORDER = new DeviceRgb(203, 213, 225);
    private static final DeviceRgb HEADER_BG = new DeviceRgb(241, 245, 249);
    private static final DeviceRgb GUARANTEE_GROUP_BG = new DeviceRgb(236, 242, 250);
    private static final DeviceRgb GUARANTEE_HEADER_BG = new DeviceRgb(242, 246, 252);
    private static final DeviceRgb SELECTED_BG = new DeviceRgb(236, 253, 245);
    private static final DeviceRgb ASSISTANCE_BG = new DeviceRgb(255, 251, 235);
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final float CONTEXT_FONT_SIZE = 10f;
    private static final float SECTION_FONT_SIZE = 11f;
    private static final float TABLE_FONT_SIZE = 8.5f;
    private static final float TABLE_PADDING = 3f;
    private static final float VALUE_COLUMN_WEIGHT = 1.9f;
    private static final int DENSE_TARIFF_ROW_THRESHOLD = 12;
    private static final TableStyle DEFAULT_TABLE_STYLE = new TableStyle(TABLE_FONT_SIZE, TABLE_PADDING, 10f, false);
    private static final TableStyle ANNEX_TABLE_STYLE = new TableStyle(TABLE_FONT_SIZE, TABLE_PADDING, 10f, true);
    private static final TableStyle DENSE_TARIFF_STYLE = new TableStyle(8f, 2.2f, 9f, true);

    private final ContratService contratService;
    private final BusinessActivityRecorder businessActivityRecorder;

    @Transactional
    public byte[] generate(Long agenceId, Long contratId, Long mouvementId) {
        ContratResponse contrat = contratService.get(agenceId, contratId, mouvementId);
        if (contrat.getTypeContrat() != TypeContrat.FLOTTE) {
            throw new BadRequestException("Le document police flotte est réservé aux contrats flotte");
        }
        if (Boolean.TRUE.equals(contrat.getProspection()) || Boolean.TRUE.equals(contrat.getBrouillon())) {
            throw new BadRequestException("La police flotte est disponible uniquement après validation du contrat. Pour un devis, utilisez la proposition d'assurance.");
        }

        ContratResponse.MouvementView mouvement = resolveMouvement(contrat, mouvementId);
        byte[] result;
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PdfDocument pdf = new PdfDocument(new PdfWriter(output));
            Document document = new Document(pdf, PageSize.A4.rotate());
            document.setMargins(18, 16, 18, 16);
            document.setFont(PdfFontFactory.createFont(StandardFonts.HELVETICA));

            writeHeader(document, contrat, mouvement);
            writeContext(document, contrat, mouvement);
            writeTariff(document, contrat, false);
            writeLegend(document, contrat.getGaranties());

            int section = 2;
            if (writeFranchises(document, contrat, section)) {
                section++;
            }
            writeQuittance(document, contrat.getQuittanceGenerale(), contrat.getAssistances(), section);

            document.close();
            result = output.toByteArray();
        } catch (Exception exception) {
            throw new BadRequestException("Génération du PDF de la police flotte impossible");
        }
        List<ActivityReference> references = mouvement == null || mouvement.getId() == null ? List.of()
                : List.of(ActivityReference.of(ActivityRecordType.MOUVEMENT_CONTRAT, mouvement.getId(),
                        mouvement.getNumeroMouvement() == null ? "Mouvement du contrat" : mouvement.getNumeroMouvement()));
        businessActivityRecorder.record(ContractActivity.pdfOpened(agenceId, ContractActivity.reference(contrat),
                "PDF de la police flotte généré", "FLEET_POLICY_PDF_GENERATED", references));
        return result;
    }

    public void appendClientDocumentAnnex(
            Document document,
            Long agenceId,
            Long contratId,
            Long mouvementId,
            int annexNumber
    ) {
        if (mouvementId == null) {
            throw new BadRequestException("Le mouvement de l'annexe flotte " + annexNumber + " est introuvable");
        }
        ContratResponse contrat = contratService.get(agenceId, contratId, mouvementId);
        if (contrat.getTypeContrat() != TypeContrat.FLOTTE) {
            throw new BadRequestException("L'annexe flotte est réservée aux contrats flotte");
        }

        document.getPdfDocument().setDefaultPageSize(PageSize.A4.rotate());
        document.add(new AreaBreak(AreaBreakType.NEXT_PAGE));
        document.add(new Paragraph("ANNEXE " + annexNumber + " - POLICE FLOTTE")
                .setBold()
                .setFontSize(12)
                .setFontColor(INK)
                .setTextAlignment(TextAlignment.CENTER)
                .setMarginBottom(2));
        document.add(new Paragraph("Police N° " + safe(value(contrat.getNumeroPolice(), "-")))
                .setBold()
                .setFontSize(8)
                .setFontColor(ACCENT)
                .setTextAlignment(TextAlignment.CENTER)
                .setMarginTop(0)
                .setMarginBottom(7));
        writeTariff(document, contrat, true);
        writeLegend(document, contrat.getGaranties());
    }

    private ContratResponse.MouvementView resolveMouvement(ContratResponse contrat, Long mouvementId) {
        List<ContratResponse.MouvementView> mouvements = list(contrat.getMouvements());
        if (mouvementId != null) {
            return mouvements.stream()
                    .filter(item -> mouvementId.equals(item.getId()))
                    .findFirst()
                    .orElseThrow(() -> new BadRequestException("Mouvement introuvable pour ce contrat"));
        }
        return mouvements.stream()
                .filter(item -> !"ANNULE".equalsIgnoreCase(value(item.getStatut(), "")))
                .max(Comparator.comparing(ContratResponse.MouvementView::getId, Comparator.nullsLast(Long::compareTo)))
                .orElse(null);
    }

    private void writeHeader(Document document, ContratResponse contrat, ContratResponse.MouvementView mouvement) throws Exception {
        Table title = new Table(new float[]{1})
                .setWidth(UnitValue.createPercentValue(62))
                .setHorizontalAlignment(HorizontalAlignment.CENTER);
        title.addCell(new Cell()
                .add(new Paragraph("POLICE FLOTTE AUTOMOBILE")
                        .setBold().setFontSize(13).setTextAlignment(TextAlignment.CENTER).setFontColor(INK))
                .add(new Paragraph("ACTE N° " + movementNumber(mouvement) + " : " + movementLabel(mouvement))
                        .setBold().setFontSize(10).setTextAlignment(TextAlignment.CENTER).setFontColor(INK))
                .setBackgroundColor(HEADER_BG)
                .setBorder(new SolidBorder(ACCENT, 1.3f))
                .setPaddingTop(6)
                .setPaddingBottom(6));
        document.add(title);
        document.add(new Paragraph(" ").setMarginBottom(6));
    }

    private void writeContext(Document document, ContratResponse contrat, ContratResponse.MouvementView mouvement) {
        ClientResponse subscriber = subscriber(contrat);
        boolean subscriberPays = isSubscriberPayer(contrat, subscriber);
        Cell insuredCell = new Cell()
                .add(labelValue("Assuré : ", clientName(subscriber)))
                .add(labelValue("Adresse : ", clientAddress(subscriber)));
        if (!subscriberPays) {
            insuredCell.add(labelValue("Payeur : ", value(contrat.getPayeurPrimeNom(), "-")));
        }
        Table info = new Table(new float[]{7, 3}).setWidth(UnitValue.createPercentValue(100));
        info.addCell(insuredCell
                .setFontSize(CONTEXT_FONT_SIZE)
                .setBorder(new SolidBorder(SOFT_BORDER, 0.9f))
                .setPadding(6));
        info.addCell(new Cell()
                .add(new Paragraph("Police N° " + safe(value(contrat.getNumeroPolice(), "-"))).setBold().setFontColor(ACCENT))
                .add(new Paragraph("Date d'effet " + formatDate(mouvement == null ? contrat.getDateEffet() : mouvement.getDateEffet())
                        + "  Date d'expiration " + formatDate(mouvement == null ? contrat.getDateEcheance() : mouvement.getDateEcheance())))
                .setFontSize(CONTEXT_FONT_SIZE)
                .setTextAlignment(TextAlignment.RIGHT)
                .setBorder(new SolidBorder(SOFT_BORDER, 0.9f))
                .setPadding(6));
        document.add(info);

        Table sectionTitle = new Table(new float[]{1, 1}).setWidth(UnitValue.createPercentValue(100)).setMarginTop(5).setMarginBottom(2);
        sectionTitle.addCell(borderlessCell("I. Le tarif", TextAlignment.LEFT).setBold().setFontSize(SECTION_FONT_SIZE));
        sectionTitle.addCell(borderlessCell(value(contrat.getNumeroDossier(), "#" + contrat.getId()), TextAlignment.RIGHT)
                .setBold().setFontSize(TABLE_FONT_SIZE).setFontColor(ACCENT));
        document.add(sectionTitle);
    }

    private void writeTariff(Document document, ContratResponse contrat, boolean clientDocumentAnnex) {
        List<Target> targets = targets(contrat);
        TableStyle tableStyle = clientDocumentAnnex && targets.size() >= DENSE_TARIFF_ROW_THRESHOLD
                ? DENSE_TARIFF_STYLE
                : clientDocumentAnnex ? ANNEX_TABLE_STYLE : DEFAULT_TABLE_STYLE;
        List<ContratResponse.GarantieView> guarantees = vehicleGuarantees(contrat.getGaranties());
        List<String> codes = guaranteeCodes(guarantees);
        boolean hasDcCapital = codes.contains("DC");
        boolean showAssistance = !list(contrat.getAssistances()).isEmpty();
        boolean showPfOrPtc = targets.stream().anyMatch(target -> !target.pfOuPtc().isBlank());
        boolean showEnergy = targets.stream().anyMatch(target -> !value(target.energie(), "").isBlank());
        int valueColumns = hasDcCapital ? 4 : 3;
        int guaranteeColumns = Math.max(1, codes.size() + (showAssistance ? 2 : 0));
        int columnCount = 6 + (showPfOrPtc ? 1 : 0) + (showEnergy ? 1 : 0)
                + valueColumns + guaranteeColumns;
        float availableWidth = document.getPdfDocument().getDefaultPageSize().getWidth()
                - document.getLeftMargin() - document.getRightMargin();
        PdfFont valueFont = document.getPdfDocument().getDefaultFont();
        float[] valueWidths = new float[valueColumns];
        String[] valueHeaders = {"Valeur à", "vénale", "Valeur des", "Capital"};
        for (int index = 0; index < valueColumns; index++) {
            valueWidths[index] = valueFont.getWidth(valueHeaders[index], tableStyle.fontSize()) * 1.1f
                    + 2 * tableStyle.padding() + 4;
        }
        for (Target target : targets) {
            BigDecimal[] values = {target.valeurNeuf(), target.valeurVenale(), target.valeurGlace(),
                    hasDcCapital ? capitalFor(guaranteesFor(guarantees, target), "DC") : null};
            for (int index = 0; index < valueColumns; index++) {
                valueWidths[index] = Math.max(valueWidths[index],
                        valueFont.getWidth(formatMoneyOrEmpty(values[index]), tableStyle.fontSize())
                                + 2 * tableStyle.padding() + 4);
            }
        }
        float[] widths = tariffWidths(codes.size(), hasDcCapital, showAssistance, showPfOrPtc, showEnergy,
                valueWidths, availableWidth);
        int firstValueColumn = 5 + (showPfOrPtc ? 1 : 0) + (showEnergy ? 1 : 0);
        Table table = new Table(UnitValue.createPercentArray(widths))
                .setFixedLayout()
                .setWidth(UnitValue.createPercentValue(100))
                .setKeepTogether(false);

        addHeader(table, "Usage", 2, 1, HEADER_BG, tableStyle);
        addHeader(table, "Marque", 2, 1, HEADER_BG, tableStyle);
        addHeader(table, "N°\nd'immatric", 2, 1, HEADER_BG, tableStyle);
        addHeader(table, "N°\nattestation", 2, 1, HEADER_BG, tableStyle);
        addHeader(table, "Date de\nMC", 2, 1, HEADER_BG, tableStyle);
        if (showPfOrPtc) {
            addHeader(table, "PF/PTC", 2, 1, HEADER_BG, tableStyle);
        }
        if (showEnergy) {
            addHeader(table, "ÉNERGIE", 2, 1, HEADER_BG, tableStyle);
        }
        addHeader(table, "VALEURS", 1, valueColumns, HEADER_BG, tableStyle);
        addHeader(table, "GARANTIES ASSURÉES", 1, guaranteeColumns, GUARANTEE_GROUP_BG, tableStyle);
        addHeader(table, "Montant\ntotal", 2, 1, HEADER_BG, tableStyle);
        addHeader(table, "Valeur à\nneuf", 1, 1, HEADER_BG, tableStyle);
        addHeader(table, "Valeur\nvénale", 1, 1, HEADER_BG, tableStyle);
        addHeader(table, "Valeur des\nglaces", 1, 1, HEADER_BG, tableStyle);
        if (hasDcCapital) {
            addHeader(table, "Capital\nDC", 1, 1, HEADER_BG, tableStyle);
        }
        if (codes.isEmpty() && !showAssistance) {
            addHeader(table, "-", 1, 1, GUARANTEE_HEADER_BG, tableStyle);
        } else {
            codes.forEach(code -> addHeader(table, code, 1, 1, GUARANTEE_HEADER_BG, tableStyle));
        }
        if (showAssistance) {
            addHeader(table, "ASSISTANCE", 1, 1, ASSISTANCE_BG, tableStyle);
            addHeader(table, "PRIME\nTTC", 1, 1, ASSISTANCE_BG, tableStyle);
        }

        BigDecimal rowsTotal = BigDecimal.ZERO;
        for (Target target : targets) {
            List<ContratResponse.GarantieView> rowGuarantees = guaranteesFor(guarantees, target);
            QuittanceResponse.TargetSummary summary = summaryFor(contrat, target);
            BigDecimal assistancePrime = assistancePrimeFor(contrat, target);
            BigDecimal rowTotal = (summary == null ? BigDecimal.ZERO : zero(summary.getPrimeTotale())).add(assistancePrime);
            rowsTotal = rowsTotal.add(rowTotal);

            table.addCell(valueCell(target.usageLabel(), TextAlignment.LEFT, tableStyle));
            table.addCell(valueCell(target.marque(), TextAlignment.LEFT, tableStyle));
            table.addCell(valueCell(target.immatriculation(), TextAlignment.CENTER, tableStyle));
            table.addCell(valueCell(target.numeroAttestation(), TextAlignment.CENTER, tableStyle));
            table.addCell(valueCell(formatDate(target.dateMiseEnCirculation()), TextAlignment.CENTER, tableStyle));
            if (showPfOrPtc) {
                table.addCell(valueCell(target.pfOuPtc(), TextAlignment.CENTER, tableStyle));
            }
            if (showEnergy) {
                table.addCell(valueCell(target.energie(), TextAlignment.CENTER, tableStyle));
            }
            table.addCell(singleLineValueCell(formatMoneyOrEmpty(target.valeurNeuf()), valueFont, widths[firstValueColumn], tableStyle));
            table.addCell(singleLineValueCell(formatMoneyOrEmpty(target.valeurVenale()), valueFont, widths[firstValueColumn + 1], tableStyle));
            table.addCell(singleLineValueCell(formatMoneyOrEmpty(target.valeurGlace()), valueFont, widths[firstValueColumn + 2], tableStyle));
            if (hasDcCapital) {
                table.addCell(singleLineValueCell(formatMoneyOrEmpty(capitalFor(rowGuarantees, "DC")), valueFont,
                        widths[firstValueColumn + 3], tableStyle));
            }
            if (codes.isEmpty() && !showAssistance) {
                table.addCell(valueCell("-", TextAlignment.CENTER, tableStyle));
            } else {
                codes.forEach(code -> table.addCell(guaranteeCell(markerFor(rowGuarantees, code), tableStyle)));
            }
            if (showAssistance) {
                table.addCell(assistanceCell(assistanceFor(contrat, target), tableStyle));
                table.addCell(valueCell(formatMoneyOrEmpty(assistancePrime), TextAlignment.RIGHT, tableStyle)
                        .setBackgroundColor(ASSISTANCE_BG));
            }
            table.addCell(valueCell(formatMoney(rowTotal), TextAlignment.RIGHT, tableStyle).setBold());
        }

        table.addCell(new Cell(1, columnCount - 1)
                .add(new Paragraph("TOTAL").setBold())
                .setKeepTogether(tableStyle.keepTogether())
                .setTextAlignment(TextAlignment.CENTER)
                .setBorder(new SolidBorder(BORDER, 1.2f))
                .setPadding(tableStyle.padding()));
        table.addCell(valueCell(formatMoney(rowsTotal), TextAlignment.RIGHT, tableStyle).setBold());
        document.add(table);
    }

    private void writeLegend(Document document, List<ContratResponse.GarantieView> guarantees) {
        List<ContratResponse.GarantieView> vehicleGuarantees = vehicleGuarantees(guarantees);
        List<String> codes = guaranteeCodes(vehicleGuarantees);
        if (codes.isEmpty()) {
            return;
        }
        Paragraph legend = new Paragraph().setFontSize(7f).setFontColor(ACCENT).setMarginTop(3).setMarginBottom(6);
        for (int index = 0; index < codes.size(); index++) {
            String code = codes.get(index);
            if (index > 0) {
                legend.add(" | ");
            }
            legend.add(code + ": " + value(vehicleGuarantees.stream()
                    .filter(item -> code.equals(normalize(item.getCode())))
                    .map(ContratResponse.GarantieView::getLibelle)
                    .findFirst().orElse(null), code));
        }
        document.add(legend);
    }

    private boolean writeFranchises(Document document, ContratResponse contrat, int section) {
        List<ContratResponse.VehiculeView> vehicles = list(contrat.getVehicules());
        List<ContratResponse.GarantieView> guarantees = vehicleGuarantees(contrat.getGaranties());
        List<String> usages = vehicles.stream()
                .map(item -> value(item.getUsageCode(), item.getUsageLibelle()))
                .filter(item -> !item.isBlank())
                .distinct()
                .toList();
        Map<String, List<String>> rows = new LinkedHashMap<>();
        for (String code : guaranteeCodes(guarantees)) {
            List<String> values = usages.stream().map(usage -> franchiseFor(code, usage, vehicles, guarantees)).toList();
            if (values.stream().anyMatch(item -> !"-".equals(item))) {
                rows.put(code, values);
            }
        }
        if (rows.isEmpty()) {
            return false;
        }
        List<Integer> visibleUsages = new ArrayList<>();
        for (int index = 0; index < usages.size(); index++) {
            int column = index;
            if (rows.values().stream().anyMatch(values -> !"-".equals(values.get(column)))) {
                visibleUsages.add(index);
            }
        }

        document.add(new Paragraph(toRoman(section) + ". Les franchises").setBold().setFontSize(SECTION_FONT_SIZE).setMarginTop(4).setMarginBottom(2));
        float[] widths = new float[visibleUsages.size() + 1];
        widths[0] = 1.3f;
        for (int index = 1; index < widths.length; index++) {
            widths[index] = 3f;
        }
        Table table = new Table(widths)
                .setWidth(UnitValue.createPercentValue(Math.min(62, 14 + visibleUsages.size() * 18)));
        table.addHeaderCell(headerCell("Garanties", HEADER_BG));
        visibleUsages.forEach(index -> table.addHeaderCell(headerCell("Usage " + usages.get(index), HEADER_BG)));
        rows.forEach((code, values) -> {
            table.addCell(valueCell(code, TextAlignment.CENTER).setBold());
            visibleUsages.forEach(index -> table.addCell(valueCell(values.get(index), TextAlignment.CENTER)));
        });
        document.add(table);
        return true;
    }

    private void writeQuittance(Document document, QuittanceResponse quittance,
                                List<AssistanceContratResponse> assistances, int section) {
        if (quittance == null || list(quittance.getLignes()).isEmpty()) {
            return;
        }
        List<QuittanceResponse.Ligne> lines = quittance.getLignes().stream()
                .filter(line -> Boolean.TRUE.equals(line.getGlobale()) || zero(line.getPrimeTotale()).compareTo(BigDecimal.ZERO) != 0)
                .toList();
        if (lines.isEmpty()) {
            return;
        }
        document.add(new Paragraph(toRoman(section) + ". Quittance").setBold().setFontSize(SECTION_FONT_SIZE).setMarginTop(4).setMarginBottom(2));
        Table table = new Table(new float[]{2.3f, 1.7f, 1.5f, 1.4f, 1.3f, 1.5f, 1.8f})
                .setWidth(UnitValue.createPercentValue(100));
        for (String header : List.of("Catégorie", "Prime nette", "Taxes", "TPF", "ACC", "CNPAC", "Total")) {
            table.addHeaderCell(headerCell(header, HEADER_BG));
        }
        BigDecimal assistanceNet = list(assistances).stream()
                .map(AssistanceContratResponse::getPrimeNette)
                .map(FlottePolicePdfService::zero)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal assistanceTtc = list(assistances).stream()
                .map(AssistanceContratResponse::getPrimeTotale)
                .map(FlottePolicePdfService::zero)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal assistanceTax = assistanceTtc.subtract(assistanceNet).max(BigDecimal.ZERO);
        for (QuittanceResponse.Ligne line : lines.stream().filter(item -> !Boolean.TRUE.equals(item.getGlobale())).toList()) {
            table.addCell(valueCell(value(line.getCategorie(), "-"), TextAlignment.LEFT));
            table.addCell(valueCell(formatMoney(line.getPrimeNette()), TextAlignment.RIGHT));
            table.addCell(valueCell(formatMoney(line.getTaxe()), TextAlignment.RIGHT));
            table.addCell(valueCell(formatMoney(line.getTaxeParafiscale()), TextAlignment.RIGHT));
            table.addCell(valueCell(formatMoney(line.getAccessoire()), TextAlignment.RIGHT));
            table.addCell(valueCell(formatMoney(line.getCnpac()), TextAlignment.RIGHT));
            table.addCell(valueCell(formatMoney(line.getPrimeTotale()), TextAlignment.RIGHT));
        }
        if (assistanceTtc.compareTo(BigDecimal.ZERO) != 0) {
            table.addCell(valueCell("ASSISTANCE", TextAlignment.LEFT));
            table.addCell(valueCell(formatMoney(assistanceNet), TextAlignment.RIGHT));
            table.addCell(valueCell(formatMoney(assistanceTax), TextAlignment.RIGHT));
            table.addCell(valueCell(formatMoney(BigDecimal.ZERO), TextAlignment.RIGHT));
            table.addCell(valueCell(formatMoney(BigDecimal.ZERO), TextAlignment.RIGHT));
            table.addCell(valueCell(formatMoney(BigDecimal.ZERO), TextAlignment.RIGHT));
            table.addCell(valueCell(formatMoney(assistanceTtc), TextAlignment.RIGHT));
        }
        QuittanceResponse.Ligne total = lines.stream().filter(item -> Boolean.TRUE.equals(item.getGlobale())).findFirst().orElse(null);
        if (total != null) {
            table.addCell(valueCell("TOTAL", TextAlignment.LEFT).setBold());
            table.addCell(valueCell(formatMoney(zero(total.getPrimeNette()).add(assistanceNet)), TextAlignment.RIGHT).setBold());
            table.addCell(valueCell(formatMoney(zero(total.getTaxe()).add(assistanceTax)), TextAlignment.RIGHT).setBold());
            table.addCell(valueCell(formatMoney(total.getTaxeParafiscale()), TextAlignment.RIGHT).setBold());
            table.addCell(valueCell(formatMoney(total.getAccessoire()), TextAlignment.RIGHT).setBold());
            table.addCell(valueCell(formatMoney(total.getCnpac()), TextAlignment.RIGHT).setBold());
            table.addCell(valueCell(formatMoney(zero(total.getPrimeTotale()).add(assistanceTtc)), TextAlignment.RIGHT).setBold());
        }
        document.add(table);
    }

    private List<Target> targets(ContratResponse contrat) {
        List<Target> targets = new ArrayList<>();
        List<ContratResponse.VehiculeView> vehicles = list(contrat.getVehicules());
        for (int index = 0; index < vehicles.size(); index++) {
            ContratResponse.VehiculeView item = vehicles.get(index);
            targets.add(new Target("VEHICULE", index, item.getVehiculeId(), item.getUsageCode(), item.getUsageLibelle(),
                    item.getMarque(), item.getImmatriculation(), item.getNumeroAttestation(), item.getDatePremiereCirculation(),
                    value(item.getPuissanceFiscale(), item.getPtc(), item.getSousClasse()), item.getCarburant(),
                    item.getValeurNeuf(), item.getValeurVenale(), item.getValeurGlace()));
        }
        List<ContratResponse.RemorqueView> trailers = list(contrat.getRemorques());
        for (int index = 0; index < trailers.size(); index++) {
            ContratResponse.RemorqueView item = trailers.get(index);
            targets.add(new Target("REMORQUE", index, item.getRemorqueId(), item.getUsageCode(), item.getUsageLibelle(),
                    item.getMarque(), item.getImmatriculation(), item.getNumeroAttestation(), item.getDateMiseEnCirculation(),
                    item.getPtc(), "", null, item.getValeurAssuree(), null));
        }
        return targets;
    }

    private List<ContratResponse.GarantieView> guaranteesFor(List<ContratResponse.GarantieView> guarantees, Target target) {
        return guarantees.stream().filter(item -> "VEHICULE".equals(target.kind())
                ? Objects.equals(target.id(), item.getVehiculeId())
                : Objects.equals(target.id(), item.getRemorqueId())).toList();
    }

    private QuittanceResponse.TargetSummary summaryFor(ContratResponse contrat, Target target) {
        List<QuittanceResponse.TargetSummary> summaries = list(contrat.getTargetSummaries());
        return summaries.stream().filter(item -> target.kind().equals(item.getKind())
                && ("VEHICULE".equals(target.kind())
                ? Integer.valueOf(target.index()).equals(item.getVehiculeIndex())
                : Integer.valueOf(target.index()).equals(item.getRemorqueIndex()))).findFirst().orElse(null);
    }

    private String assistanceFor(ContratResponse contrat, Target target) {
        if (!"VEHICULE".equals(target.kind())) {
            return "";
        }
        return list(contrat.getAssistances()).stream()
                .filter(item -> Objects.equals(target.id(), item.getVehiculeId()))
                .map(item -> value(item.getProduit(), ""))
                .filter(item -> !item.isBlank())
                .distinct()
                .reduce((left, right) -> left + " / " + right)
                .orElse("");
    }

    private BigDecimal assistancePrimeFor(ContratResponse contrat, Target target) {
        if (!"VEHICULE".equals(target.kind())) {
            return BigDecimal.ZERO;
        }
        return list(contrat.getAssistances()).stream()
                .filter(item -> Objects.equals(target.id(), item.getVehiculeId()))
                .map(AssistanceContratResponse::getPrimeTotale)
                .map(FlottePolicePdfService::zero)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private List<ContratResponse.GarantieView> vehicleGuarantees(List<ContratResponse.GarantieView> guarantees) {
        return list(guarantees).stream().filter(item -> !"PERSONNE".equals(normalize(item.getTypeGarantie()))).toList();
    }

    private List<String> guaranteeCodes(List<ContratResponse.GarantieView> guarantees) {
        List<String> preferred = List.of("RC", "DR", "V", "I", "BG", "DC", "RF", "DV", "RVE", "BOR", "BTP", "VOR", "PF");
        Set<String> present = new LinkedHashSet<>();
        guarantees.stream().map(item -> normalize(item.getCode())).filter(item -> !item.isBlank()).forEach(present::add);
        List<String> result = new ArrayList<>();
        preferred.stream().filter(present::remove).forEach(result::add);
        result.addAll(present.stream().sorted().toList());
        return result;
    }

    private String markerFor(List<ContratResponse.GarantieView> guarantees, String code) {
        ContratResponse.GarantieView guarantee = guarantees.stream()
                .filter(item -> code.equals(normalize(item.getCode())))
                .findFirst().orElse(null);
        if (guarantee == null) {
            return "";
        }
        if ("DV".equals(code) && zero(guarantee.getTauxFranchise()).compareTo(BigDecimal.ZERO) > 0) {
            return "FR" + formatCompact(guarantee.getTauxFranchise()) + "%";
        }
        return "X";
    }

    private BigDecimal capitalFor(List<ContratResponse.GarantieView> guarantees, String code) {
        return guarantees.stream().filter(item -> code.equals(normalize(item.getCode())))
                .map(item -> item.getCapital() == null ? item.getValeurAssuree() : item.getCapital())
                .findFirst().orElse(null);
    }

    private String franchiseFor(
            String code,
            String usage,
            List<ContratResponse.VehiculeView> vehicles,
            List<ContratResponse.GarantieView> guarantees
    ) {
        Set<Long> vehicleIds = new LinkedHashSet<>();
        vehicles.stream()
                .filter(item -> usage.equals(value(item.getUsageCode(), item.getUsageLibelle())))
                .map(ContratResponse.VehiculeView::getVehiculeId)
                .forEach(vehicleIds::add);
        return guarantees.stream()
                .filter(item -> code.equals(normalize(item.getCode())) && vehicleIds.contains(item.getVehiculeId()))
                .map(this::franchiseLabel)
                .filter(item -> !item.isBlank())
                .distinct()
                .reduce((left, right) -> left + " / " + right)
                .orElse("-");
    }

    private String franchiseLabel(ContratResponse.GarantieView guarantee) {
        BigDecimal rate = zero(guarantee.getTauxFranchise());
        BigDecimal minimum = zero(guarantee.getFranchiseMinimale());
        if (rate.compareTo(BigDecimal.ZERO) <= 0 && minimum.compareTo(BigDecimal.ZERO) <= 0) {
            return "";
        }
        if (rate.compareTo(BigDecimal.ZERO) > 0 && minimum.compareTo(BigDecimal.ZERO) > 0) {
            return formatCompact(rate) + " % avec min " + formatCompact(minimum) + " DH";
        }
        return rate.compareTo(BigDecimal.ZERO) > 0 ? formatCompact(rate) + " %" : formatCompact(minimum) + " DH";
    }

    private ClientResponse subscriber(ContratResponse contrat) {
        return list(contrat.getClients()).stream()
                .filter(item -> "SOUSCRIPTEUR".equals(item.getRole()))
                .map(ContratResponse.ClientLink::getClient)
                .findFirst().orElse(null);
    }

    private String clientName(ClientResponse client) {
        return client == null ? "-" : value(client.getNomAffichage(), client.getRaisonSociale(),
                (value(client.getPrenom(), "") + " " + value(client.getNom(), "")).trim());
    }

    private String clientAddress(ClientResponse client) {
        if (client == null) {
            return "-";
        }
        String address = value(client.getAdresse(), "");
        String city = value(client.getVille(), "");
        return address.isBlank() ? value(city, "-") : city.isBlank() ? address : address + ", " + city;
    }

    private boolean isSubscriberPayer(ContratResponse contrat, ClientResponse subscriber) {
        if (contrat.getTypePayeurPrime() == null || "SOUSCRIPTEUR".equals(contrat.getTypePayeurPrime().name())) {
            return true;
        }
        return contrat.getPayeurPrimeClientId() != null && subscriber != null && subscriber.getId() != null
                && contrat.getPayeurPrimeClientId().equals(subscriber.getId());
    }

    private String movementNumber(ContratResponse.MouvementView movement) {
        return movement == null ? "1" : value(movement.getNumeroMouvement(), "1");
    }

    private String movementLabel(ContratResponse.MouvementView movement) {
        return movement == null ? "Affaire nouvelle" : value(movement.getLibelle(), "Affaire nouvelle");
    }

    private Paragraph labelValue(String label, String content) {
        return new Paragraph().add(new Text(label).setBold().setFontColor(ACCENT)).add(safe(content));
    }

    private Cell borderlessCell(String content, TextAlignment alignment) {
        return new Cell().add(new Paragraph(safe(content))).setBorder(null).setPadding(0).setTextAlignment(alignment);
    }

    private void addHeader(Table table, String content, int rowSpan, int colSpan, DeviceRgb background) {
        addHeader(table, content, rowSpan, colSpan, background, DEFAULT_TABLE_STYLE);
    }

    private void addHeader(
            Table table,
            String content,
            int rowSpan,
            int colSpan,
            DeviceRgb background,
            TableStyle style
    ) {
        table.addHeaderCell(new Cell(rowSpan, colSpan)
                .add(new Paragraph(safe(content)).setBold().setFixedLeading(style.leading()))
                .setKeepTogether(style.keepTogether())
                .setTextAlignment(TextAlignment.CENTER)
                .setVerticalAlignment(com.itextpdf.layout.property.VerticalAlignment.MIDDLE)
                .setFontSize(style.fontSize())
                .setBackgroundColor(background)
                .setBorder(new SolidBorder(BORDER, 1f))
                .setPadding(style.padding()));
    }

    private Cell headerCell(String content, DeviceRgb background) {
        return new Cell().add(new Paragraph(safe(content)).setBold())
                .setTextAlignment(TextAlignment.CENTER).setFontSize(TABLE_FONT_SIZE)
                .setBackgroundColor(background).setBorder(new SolidBorder(BORDER, 1f)).setPadding(TABLE_PADDING);
    }

    private Cell valueCell(String content, TextAlignment alignment) {
        return valueCell(content, alignment, DEFAULT_TABLE_STYLE);
    }

    private Cell valueCell(String content, TextAlignment alignment, TableStyle style) {
        return new Cell().add(new Paragraph(safe(content)).setFixedLeading(style.leading()))
                .setKeepTogether(style.keepTogether())
                .setTextAlignment(alignment).setFontSize(style.fontSize())
                .setBorder(new SolidBorder(BORDER, 1f)).setPadding(style.padding());
    }

    private Cell guaranteeCell(String content) {
        return guaranteeCell(content, DEFAULT_TABLE_STYLE);
    }

    private Cell guaranteeCell(String content, TableStyle style) {
        Cell cell = valueCell(content, TextAlignment.CENTER, style).setBold();
        if (!content.isBlank()) {
            cell.setBackgroundColor(SELECTED_BG);
        }
        return cell;
    }

    private Cell assistanceCell(String content) {
        return assistanceCell(content, DEFAULT_TABLE_STYLE);
    }

    private Cell assistanceCell(String content, TableStyle style) {
        TableStyle assistanceStyle = new TableStyle(style.fontSize() - 0.5f, style.padding(),
                style.leading() - 0.5f, style.keepTogether());
        return valueCell(content, TextAlignment.CENTER, assistanceStyle).setBackgroundColor(ASSISTANCE_BG);
    }

    private Cell singleLineValueCell(String content, PdfFont font, float cellWidth, TableStyle style) {
        float availableWidth = Math.max(1, cellWidth - 2 * style.padding() - 2);
        float textWidth = font.getWidth(content, style.fontSize());
        float fontSize = textWidth > availableWidth ? style.fontSize() * availableWidth / textWidth : style.fontSize();
        Paragraph paragraph = new Paragraph(content).setFont(font).setFontSize(fontSize)
                .setFixedLeading(style.leading()).setMargin(0);
        paragraph.setProperty(Property.SPLIT_CHARACTERS, (ISplitCharacters) (glyphs, position) -> false);
        return new Cell().add(paragraph).setKeepTogether(style.keepTogether())
                .setTextAlignment(TextAlignment.CENTER)
                .setBorder(new SolidBorder(BORDER, 1f)).setPadding(style.padding());
    }

    private Cell withBold(Cell cell, boolean bold) {
        return bold ? cell.setBold() : cell;
    }

    private float[] tariffWidths(
            int codeCount,
            boolean hasDcCapital,
            boolean showAssistance,
            boolean showPfOrPtc,
            boolean showEnergy,
            float[] valueWidths,
            float availableWidth
    ) {
        List<Float> widths = new ArrayList<>(List.of(1.0f, 1.5f, 2.3f, 2.0f, 1.35f));
        if (showPfOrPtc) {
            widths.add(0.9f);
        }
        if (showEnergy) {
            widths.add(1.15f);
        }
        widths.addAll(List.of(VALUE_COLUMN_WEIGHT, VALUE_COLUMN_WEIGHT, VALUE_COLUMN_WEIGHT));
        if (hasDcCapital) {
            widths.add(VALUE_COLUMN_WEIGHT);
        }
        int renderedGuarantees = codeCount == 0 && !showAssistance ? 1 : codeCount;
        for (int index = 0; index < renderedGuarantees; index++) {
            widths.add(0.58f);
        }
        if (showAssistance) {
            widths.add(1.4f);
            widths.add(1.25f);
        }
        widths.add(1.55f);
        float totalWeight = 0;
        for (float width : widths) totalWeight += width;
        float valueWeight = VALUE_COLUMN_WEIGHT * valueWidths.length;
        float requestedValueWidth = 0;
        for (float width : valueWidths) requestedValueWidth += width;
        // Reclaim unused value space without letting unusually large amounts crowd out vehicle details.
        float valueScale = Math.min(1, availableWidth * valueWeight / totalWeight / requestedValueWidth);
        float otherColumnScale = (availableWidth - requestedValueWidth * valueScale) / (totalWeight - valueWeight);
        int firstValueColumn = 5 + (showPfOrPtc ? 1 : 0) + (showEnergy ? 1 : 0);
        float[] result = new float[widths.size()];
        for (int index = 0; index < widths.size(); index++) {
            int valueIndex = index - firstValueColumn;
            result[index] = valueIndex >= 0 && valueIndex < valueWidths.length
                    ? valueWidths[valueIndex] * valueScale
                    : widths.get(index) * otherColumnScale;
        }
        return result;
    }

    private static String formatDate(LocalDate date) {
        return date == null ? "-" : date.format(DATE_FORMAT);
    }

    private static String formatMoneyOrEmpty(BigDecimal amount) {
        return amount == null || amount.compareTo(BigDecimal.ZERO) == 0 ? "" : formatMoney(amount);
    }

    private static String formatMoney(BigDecimal amount) {
        DecimalFormat format = decimalFormat("#,##0.00");
        return format.format(zero(amount));
    }

    private static String formatCompact(BigDecimal amount) {
        return decimalFormat("#,##0.####").format(zero(amount));
    }

    private static DecimalFormat decimalFormat(String pattern) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.FRANCE);
        symbols.setGroupingSeparator(' ');
        symbols.setDecimalSeparator(',');
        return new DecimalFormat(pattern, symbols);
    }

    private static BigDecimal zero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static String normalize(String value) {
        return value(value, "").toUpperCase(Locale.ROOT);
    }

    private static String value(Object... values) {
        for (Object item : values) {
            if (item != null && !String.valueOf(item).trim().isBlank()) {
                return String.valueOf(item).trim();
            }
        }
        return "";
    }

    private static String safe(String value) {
        return value(value, "")
                .replace('\u00A0', ' ')
                .replace('\u202F', ' ')
                .replace('’', '\'')
                .replace('–', '-')
                .replace('—', '-')
                .replaceAll("[^\\u0020-\\u00FF]", " ")
                .trim();
    }

    private static String toRoman(int value) {
        return switch (value) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            default -> String.valueOf(value);
        };
    }

    private static <T> List<T> list(List<T> values) {
        return values == null ? List.of() : values;
    }

    private record TableStyle(float fontSize, float padding, float leading, boolean keepTogether) {
    }

    private record Target(
            String kind,
            int index,
            Long id,
            String usageCode,
            String usageLibelle,
            String marque,
            String immatriculation,
            String numeroAttestation,
            LocalDate dateMiseEnCirculation,
            String pfOuPtc,
            String energie,
            BigDecimal valeurNeuf,
            BigDecimal valeurVenale,
            BigDecimal valeurGlace
    ) {
        private String usageLabel() {
            return value(usageCode, usageLibelle, "-");
        }
    }
}
