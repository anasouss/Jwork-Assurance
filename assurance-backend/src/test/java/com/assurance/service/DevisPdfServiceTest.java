package com.assurance.service;

import com.assurance.activity.ActivityAction;
import com.assurance.activity.ActivityChange;
import com.assurance.activity.ActivityCommand;
import com.assurance.activity.ActivityRecordType;
import com.assurance.activity.ActivityReference;
import com.assurance.activity.BusinessActivityRecorder;
import com.assurance.exception.ResourceNotFoundException;

import com.assurance.dto.request.DevisPdfFilterRequest;
import com.assurance.dto.response.QuittanceResponse;
import com.assurance.entity.AssistanceContrat;
import com.assurance.entity.Contrat;
import com.assurance.entity.ContratGarantie;
import com.assurance.entity.Garantie;
import com.assurance.entity.Marque;
import com.assurance.entity.Remorque;
import com.assurance.entity.Usage;
import com.assurance.entity.Vehicule;
import com.assurance.repository.ContratRepository;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;

import javax.imageio.ImageIO;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class DevisPdfServiceTest {
    private final ContratRepository contrats = mock(ContratRepository.class);
    private final ElementFacturableCibleService amounts = mock(ElementFacturableCibleService.class);
    private final BusinessActivityRecorder activity = mock(BusinessActivityRecorder.class);
    private final DevisPdfService service = new DevisPdfService(contrats, amounts, new RichTextPdfRenderer(), activity);
    private Contrat contrat;

    @TempDir
    Path previews;

    @Test
    void logsSuccessfulGenerationAgainstTheQuote() {
        assertThat(service.generate(1L, 10L, null)).isNotEmpty();
        ActivityCommand command = recordedScope("Tous les véhicules et remorques", "1", "1");
        assertThat(command.action()).isEqualTo(ActivityAction.OPENED);
        assertThat(command.agenceId()).isEqualTo(1L);
        assertThat(command.subject().id()).isEqualTo("10");
        assertThat(command.origin()).isEqualTo("QUOTE_PDF_GENERATED");
        assertThat(command.references()).isEmpty();
    }

    @Test
    void doesNotLogAnInaccessibleQuote() {
        assertThatThrownBy(() -> service.generate(2L, 10L, null)).isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(activity);
    }

    @BeforeEach
    void setUp() {
        contrat = Contrat.builder().prospection(true).numeroDevis("DEV26-TEST")
                .dateEffet(LocalDate.of(2027, 1, 1)).dateEcheance(LocalDate.of(2027, 12, 31)).build();
        contrat.setId(10L);
        Usage vehicleUsage = Usage.builder().code("C2").libelle("Transport").build();
        vehicleUsage.setId(1L);
        Vehicule vehicle = Vehicule.builder().contrat(contrat).usage(vehicleUsage).immatriculation("VEHICLE-001").build();
        vehicle.setId(20L);
        contrat.getVehicules().add(vehicle);
        Usage trailerUsage = Usage.builder().code("REMORQUE").libelle("Remorque").build();
        trailerUsage.setId(2L);
        Remorque trailer = trailer(30L, "TRAILER-001", trailerUsage);
        contrat.getRemorques().add(trailer);
        Garantie garantie = Garantie.builder().code("DV").libelle("Dommages au vehicule").build();
        garantie.setId(40L);
        contrat.getGaranties().add(ContratGarantie.builder().contrat(contrat).vehicule(vehicle)
                .garantie(garantie).prime(new BigDecimal("1000")).build());
        contrat.getGaranties().add(ContratGarantie.builder().contrat(contrat).remorque(trailer)
                .garantie(garantie).prime(new BigDecimal("200")).tauxFranchise(new BigDecimal("3"))
                .franchiseMinimale(new BigDecimal("1000")).build());
        when(contrats.findByAgenceIdAndId(1L, 10L)).thenReturn(Optional.of(contrat));
        when(amounts.calculer(any(), any(), any(), any())).thenAnswer(invocation -> {
            List<Vehicule> vehicles = invocation.getArgument(2);
            List<Remorque> trailers = invocation.getArgument(3);
            List<QuittanceResponse.TargetSummary> results = new ArrayList<>();
            for (int index = 0; index < vehicles.size(); index++) {
                results.add(QuittanceResponse.TargetSummary.builder().kind("VEHICULE").vehiculeIndex(index)
                        .primeTotale(new BigDecimal("1000.00")).build());
            }
            for (int index = 0; index < trailers.size(); index++) {
                results.add(QuittanceResponse.TargetSummary.builder().kind("REMORQUE").remorqueIndex(index)
                        .primeTotale(new BigDecimal("200.00")).build());
            }
            return results;
        });
    }

    @Test
    void completeProposalIncludesTrailerValueGuaranteesDeductiblesAndCombinedTotal() throws Exception {
        byte[] bytes = service.generate(1L, 10L, null);
        try (PDDocument pdf = PDDocument.load(bytes)) {
            String text = new PDFTextStripper().getText(pdf).replace('\u00a0', ' ');
            assertThat(text).contains("VEHICLE-001", "TRAILER-001", "Valeur assurée : 900 000,00",
                    "TOTAL GENERAL", "1 200,00", "Usage REMORQUE", "3% avec minimum 1 000 DH")
                    .doesNotContain("TOTAL VEHICULES", "TOTAL REMORQUES");
            assertThat(text.indexOf("TRAILER-001")).isGreaterThan(text.indexOf("VEHICLE-001"));
            assertThat(text.indexOf("TOTAL GENERAL")).isEqualTo(text.lastIndexOf("TOTAL GENERAL"));
            Files.write(previews.resolve("devis-trailers.pdf"), bytes);
            ImageIO.write(new PDFRenderer(pdf).renderImageWithDPI(0, 130), "png", previews.resolve("devis-trailers.png").toFile());
        }
    }

    @Test
    void trailerOnlySelectionDoesNotIncludeVehicles() throws Exception {
        var filter = new DevisPdfFilterRequest();
        filter.setRemorqueIds(List.of(30L, 999L, 30L));
        assertThat(text(filter)).contains("TRAILER-001", "200,00").doesNotContain("VEHICLE-001", "TOTAL VEHICULES");
        assertThat(recordedScope("Sélection spécifique", "0", "1").references())
                .containsExactly(ActivityReference.of(ActivityRecordType.REMORQUE, 30L, "TRAILER-001"));
    }

    @Test
    void vehicleOnlySelectionDoesNotIncludeTrailersOrTheirGuarantees() throws Exception {
        var filter = new DevisPdfFilterRequest();
        filter.setVehiculeIds(List.of(20L));
        assertThat(text(filter)).contains("VEHICLE-001").doesNotContain("TRAILER-001", "Usage REMORQUE");
        assertThat(recordedScope("Sélection spécifique", "1", "0").references())
                .containsExactly(ActivityReference.of(ActivityRecordType.VEHICULE, 20L, "VEHICLE-001"));
    }

    @Test
    void usageSelectionIncludesMatchingTrailersAndExcludesInactiveOnes() throws Exception {
        Remorque inactive = trailer(31L, "INACTIVE-TRAILER", contrat.getRemorques().iterator().next().getUsage());
        inactive.setActif(false);
        contrat.getRemorques().add(inactive);
        var filter = new DevisPdfFilterRequest();
        filter.setUsageIds(List.of(2L));
        assertThat(text(filter)).contains("TRAILER-001").doesNotContain("VEHICLE-001", "INACTIVE-TRAILER");
        assertThat(recordedScope("Usages spécifiques", "0", "1").references())
                .containsExactly(ActivityReference.of(ActivityRecordType.USAGE, 2L, "Remorque"));
    }

    @Test
    void identifiesMixedFiltersWithoutRenamingTheActivity() {
        var filter = new DevisPdfFilterRequest();
        filter.setVehiculeIds(List.of(20L));
        filter.setUsageIds(List.of(2L));
        assertThat(service.generate(1L, 10L, filter)).isNotEmpty();
        ActivityCommand command = recordedScope("Sélection spécifique et usages spécifiques", "1", "1");
        assertThat(command.title()).isEqualTo("PDF du devis généré");
        assertThat(command.references()).extracting(ActivityReference::type)
                .containsExactly(ActivityRecordType.VEHICULE, ActivityRecordType.REMORQUE, ActivityRecordType.USAGE);
    }

    private ActivityCommand recordedScope(String scope, String vehicles, String trailers) {
        ArgumentCaptor<ActivityCommand> event = ArgumentCaptor.forClass(ActivityCommand.class);
        verify(activity).record(event.capture());
        ActivityCommand command = event.getValue();
        assertThat(command.changes()).extracting(ActivityChange::afterValue).containsExactly(scope, vehicles, trailers);
        return command;
    }

    @Test
    void largeTrailerTableContinuesAcrossLandscapePages() throws Exception {
        Usage usage = contrat.getRemorques().iterator().next().getUsage();
        for (int index = 2; index <= 70; index++) {
            contrat.getRemorques().add(trailer(30L + index, "TRAILER-" + String.format("%03d", index), usage));
        }
        byte[] bytes = service.generate(1L, 10L, null);
        try (PDDocument pdf = PDDocument.load(bytes)) {
            assertThat(pdf.getNumberOfPages()).isGreaterThan(1);
            assertThat(new PDFTextStripper().getText(pdf).replace('\u00a0', ' '))
                    .contains("TRAILER-070", "TOTAL GENERAL", "15 000,00")
                    .doesNotContain("TOTAL VEHICULES", "TOTAL REMORQUES");
            for (int page = 0; page < pdf.getNumberOfPages(); page++) {
                assertThat(pdf.getPage(page).getMediaBox().getWidth()).isGreaterThan(pdf.getPage(page).getMediaBox().getHeight());
                ImageIO.write(new PDFRenderer(pdf).renderImageWithDPI(page, 100), "png",
                        previews.resolve("devis-multipage-" + page + ".png").toFile());
            }
        }
    }

    @Test
    void fitsAmountsOnOneLineWithManyGuaranteesInLandscapeA4() throws Exception {
        var vehicle = contrat.getVehicules().iterator().next();
        vehicle.setValeurNeuf(new BigDecimal("1731720.76"));
        vehicle.setValeurVenale(new BigDecimal("731730.76"));
        vehicle.setValeurGlace(new BigDecimal("60000"));
        vehicle.setCarburant("ESSENCE");
        vehicle.setPuissanceFiscale("12");
        for (String code : List.of("RC", "V", "I", "BG", "DC", "DR", "RVE", "RF")) {
            addCoverage(vehicle, code);
        }
        contrat.getAssistances().add(AssistanceContrat.builder().vehicule(vehicle).contrat(contrat)
                .produit("F3-PREMIUM FL").primeTotale(new BigDecimal("355")).build());
        assertTariffLayout("devis-amounts", 842f, "1 731 720,76", "731 730,76", "60 000,00", "30 000,00", "1 555,00",
                "REMORQUE KRONE", "12/06/2024", "Énergie", "Essence", "F3-PREMIUM FL");
    }

    @Test
    void widensAnOverfullTableWithoutSplittingItsAmounts() throws Exception {
        var vehicle = contrat.getVehicules().iterator().next();
        vehicle.setValeurNeuf(new BigDecimal("99999999999.99"));
        for (int i = 1; i <= 26; i++) {
            addCoverage(vehicle, "G" + i);
        }
        assertTariffLayout("devis-wide", 1191f, "99 999 999 999,99", "1 200,00");
    }

    private void assertTariffLayout(String name, float expectedPageWidth, String... amountsOnOneLine) throws Exception {
        byte[] bytes = service.generate(1L, 10L, null);
        try (PDDocument pdf = PDDocument.load(bytes)) {
            var fontSizesByRow = new HashMap<Float, TreeSet<Float>>();
            var firstSizeByRow = new HashMap<Float, Float>();
            var rowText = new HashMap<Float, StringBuilder>();
            var stripper = new PDFTextStripper() {
                @Override
                protected void writeString(String text, List<TextPosition> positions) throws java.io.IOException {
                    for (TextPosition position : positions) {
                        float y = position.getYDirAdj();
                        firstSizeByRow.putIfAbsent(y, position.getFontSize());
                        fontSizesByRow.computeIfAbsent(y, ignored -> new TreeSet<>()).add(position.getFontSize());
                        rowText.computeIfAbsent(y, ignored -> new StringBuilder()).append(position.getUnicode());
                    }
                    super.writeString(text, positions);
                }
            };
            stripper.setSortByPosition(true);
            String text = stripper.getText(pdf).replace('\u00a0', ' ');
            assertThat(text).contains(amountsOnOneLine);
            var vehicleRow = rowText.entrySet().stream()
                    .filter(row -> row.getValue().toString().contains("VEHICLE-001")).findFirst().orElseThrow();
            var sizes = new TreeSet<Float>();
            fontSizesByRow.forEach((y, fonts) -> {
                if (Math.abs(y - vehicleRow.getKey()) <= 1f) {
                    sizes.addAll(fonts);
                }
            });
            float base = firstSizeByRow.get(vehicleRow.getKey());
            assertThat(base).isBetween(7.5f, 8.5f);
            sizes.headSet(base).clear();
            float boost = sizes.contains(base + 0.75f) ? 0.25f : 0;
            assertThat(sizes).containsExactly(base, base + 0.25f + boost, base + 0.5f + boost);
            assertThat(pdf.getPage(0).getMediaBox().getWidth()).isEqualTo(expectedPageWidth,
                    org.assertj.core.data.Offset.offset(1f));
            Files.write(previews.resolve(name + ".pdf"), bytes);
            ImageIO.write(new PDFRenderer(pdf).renderImageWithDPI(0, 130), "png", previews.resolve(name + ".png").toFile());
        }
    }

    private void addCoverage(Vehicule vehicle, String code) {
        var coverage = Garantie.builder().code(code).libelle(code).build();
        contrat.getGaranties().add(ContratGarantie.builder().contrat(contrat).vehicule(vehicle)
                .garantie(coverage).prime(BigDecimal.TEN).capital(new BigDecimal("30000")).build());
    }

    @Test
    void franchiseTableContinuesWithAnotherColumnGroupWhenUsagesExceedPageWidth() throws Exception {
        Garantie coverage = contrat.getGaranties().get(0).getGarantie();
        for (int index = 1; index <= 7; index++) {
            Usage usage = Usage.builder().code("U" + index).build();
            usage.setId(100L + index);
            Remorque trailer = trailer(100L + index, "FRANCHISE-" + index, usage);
            contrat.getRemorques().add(trailer);
            contrat.getGaranties().add(ContratGarantie.builder().contrat(contrat).remorque(trailer)
                    .garantie(coverage).prime(BigDecimal.TEN).tauxFranchise(new BigDecimal("3"))
                    .franchiseMinimale(new BigDecimal("1000")).build());
        }

        byte[] bytes = service.generate(1L, 10L, null);
        try (PDDocument pdf = PDDocument.load(bytes)) {
            String text = new PDFTextStripper().getText(pdf).replace('\u00a0', ' ');
            assertThat(text).contains("Usage U1", "Usage U7", "3% avec minimum 1 000 DH");
            assertThat(text.indexOf("Garanties")).isNotEqualTo(text.lastIndexOf("Garanties"));
            var renderer = new PDFRenderer(pdf);
            for (int page = 0; page < pdf.getNumberOfPages(); page++) {
                ImageIO.write(renderer.renderImageWithDPI(page, 130), "png",
                        previews.resolve("devis-franchises-" + page + ".png").toFile());
            }
        }
    }

    private Remorque trailer(Long id, String plate, Usage usage) {
        Remorque trailer = Remorque.builder().contrat(contrat).usage(usage).immatriculation(plate)
                .marque(Marque.builder().libelle("KRONE").build()).ptc("32")
                .dateMiseEnCirculation(LocalDate.of(2024, 6, 12)).valeurAssuree(new BigDecimal("900000")).build();
        trailer.setId(id);
        return trailer;
    }

    private String text(DevisPdfFilterRequest filter) throws Exception {
        try (PDDocument pdf = PDDocument.load(service.generate(1L, 10L, filter))) {
            return new PDFTextStripper().getText(pdf);
        }
    }
}
