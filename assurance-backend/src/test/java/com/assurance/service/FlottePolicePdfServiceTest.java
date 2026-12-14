package com.assurance.service;

import com.assurance.activity.BusinessActivityRecorder;
import com.assurance.dto.response.ContratResponse;
import com.assurance.enums.TypeContrat;
import com.itextpdf.kernel.geom.PageSize;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.element.Paragraph;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FlottePolicePdfServiceTest {
    private final ContratService contrats = mock(ContratService.class);
    private final FlottePolicePdfService service = new FlottePolicePdfService(
            contrats, mock(BusinessActivityRecorder.class));

    @TempDir
    Path previews;

    @Test
    void rendersTariffOnPolicyFirstPage() throws Exception {
        when(contrats.get(1L, 119L, 1L)).thenReturn(policy(6, 3));
        try (PDDocument pdf = PDDocument.load(service.generate(1L, 119L, 1L))) {
            String firstPage = pageText(pdf, 1);
            assertThat(firstPage).contains("I. Le tarif", "GARANTIES ASSURÉES", "61000-A-33",
                    "Énergie", "Essence", "731 730,76", "61005-A-33");
            render(pdf, 0, "fleet-policy.png");
        }
    }

    @Test
    void statesWhenPolicyHasNoVehiclesOrTrailers() throws Exception {
        when(contrats.get(1L, 119L, 1L)).thenReturn(policy(0, 0));
        try (PDDocument pdf = PDDocument.load(service.generate(1L, 119L, 1L))) {
            assertThat(pageText(pdf, 1)).contains("I. Le tarif", "Aucun véhicule ni remorque");
        }
    }

    @Test
    void keepsAnnexWideAcrossPageBreaksAndRepeatsTariffHeader() throws Exception {
        when(contrats.get(1L, 119L, 1L)).thenReturn(policy(65, 32));
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (Document document = new Document(new PdfDocument(new PdfWriter(bytes)), PageSize.A4)) {
            document.add(new Paragraph("Releve client"));
            service.appendClientDocumentAnnex(document, 1L, 119L, 1L, 1);
        }
        try (PDDocument pdf = PDDocument.load(bytes.toByteArray())) {
            assertThat(pdf.getNumberOfPages()).isGreaterThanOrEqualTo(3);
            assertThat(pdf.getPage(0).getMediaBox().getWidth()).isLessThan(600);
            assertThat(pdf.getPage(1).getMediaBox().getWidth()).isGreaterThan(842);
            assertThat(pdf.getPage(2).getMediaBox().getWidth()).isEqualTo(pdf.getPage(1).getMediaBox().getWidth());
            assertThat(pageText(pdf, 2)).contains("ANNEXE 1", "GARANTIES ASSURÉES", "61000-A-33");
            assertThat(pageText(pdf, 3)).contains("GARANTIES ASSURÉES");
            assertThat(new PDFTextStripper().getText(pdf)).contains("61064-A-33");
            render(pdf, 1, "fleet-annex.png");
            render(pdf, 2, "fleet-annex-continuation.png");
        }
    }

    private ContratResponse policy(int rows, int codes) {
        return ContratResponse.builder()
                .id(119L)
                .typeContrat(TypeContrat.FLOTTE)
                .numeroPolice("POLICE-TEST")
                .mouvements(List.of(ContratResponse.MouvementView.builder().id(1L).numeroMouvement("1").build()))
                .vehicules(IntStream.range(0, rows).mapToObj(i -> ContratResponse.VehiculeView.builder()
                        .vehiculeId((long) i + 1).usageCode("A").marque("VOLKSWAGEN")
                        .immatriculation((61000 + i) + "-A-33").numeroAttestation("ATTESTATION-123456")
                        .datePremiereCirculation(LocalDate.of(2024, 1, 25)).puissanceFiscale("7").carburant("ESSENCE")
                        .valeurNeuf(new BigDecimal("1731720.76")).valeurVenale(new BigDecimal("731730.76"))
                        .valeurGlace(new BigDecimal("60000")).build()).toList())
                .garanties(IntStream.range(0, codes).mapToObj(i -> ContratResponse.GarantieView.builder()
                        .vehiculeId(1L).code(i == 0 ? "RC" : "G" + i).libelle("Garantie " + i).build()).toList())
                .build();
    }

    private String pageText(PDDocument pdf, int page) throws Exception {
        PDFTextStripper stripper = new PDFTextStripper();
        stripper.setStartPage(page);
        stripper.setEndPage(page);
        return stripper.getText(pdf).replace('\u00a0', ' ');
    }

    private void render(PDDocument pdf, int pageIndex, String filename) throws Exception {
        ImageIO.write(new PDFRenderer(pdf).renderImageWithDPI(pageIndex, 95), "png",
                previews.resolve(filename).toFile());
    }
}
