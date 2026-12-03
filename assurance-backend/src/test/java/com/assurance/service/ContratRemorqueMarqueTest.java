package com.assurance.service;

import com.assurance.dto.request.CreateContratRequest;
import com.assurance.entity.Contrat;
import com.assurance.entity.Marque;
import com.assurance.entity.Remorque;
import com.assurance.repository.MarqueRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ContratRemorqueMarqueTest {
    @Mock
    private MarqueRepository marqueRepository;

    @InjectMocks
    private ContratService service;

    @Test
    void persistsCustomBrandBeforeAssigningItToASavedTrailer() {
        var input = new CreateContratRequest.RemorqueInput();
        input.setMarqueLibelle(" KRONE ");
        when(marqueRepository.findByLibelleIgnoreCase("KRONE")).thenReturn(Optional.empty());
        when(marqueRepository.save(any(Marque.class))).thenAnswer(invocation -> {
            Marque marque = invocation.getArgument(0);
            marque.setId(17L);
            return marque;
        });
        Contrat contrat = Contrat.builder()
                .dateEffet(LocalDate.of(2027, 1, 1))
                .dateEcheance(LocalDate.of(2027, 12, 31))
                .build();
        Remorque remorque = new Remorque();

        ReflectionTestUtils.invokeMethod(service, "applyRemorqueInput", contrat, remorque, input);

        assertThat(remorque.getMarque().getId()).isEqualTo(17L);
        assertThat(remorque.getMarque().getLibelle()).isEqualTo("KRONE");
        assertThat(remorque.getDateEffet()).isEqualTo(contrat.getDateEffet());
        assertThat(remorque.getDateEcheance()).isEqualTo(contrat.getDateEcheance());
        verify(marqueRepository).save(remorque.getMarque());
    }

    @Test
    void reusesExistingBrandByLabelWithoutCreatingADuplicate() {
        var input = new CreateContratRequest.RemorqueInput();
        input.setMarqueLibelle(" krone ");
        Marque existing = Marque.builder().libelle("KRONE").build();
        existing.setId(17L);
        when(marqueRepository.findByLibelleIgnoreCase("krone")).thenReturn(Optional.of(existing));
        Remorque remorque = new Remorque();

        ReflectionTestUtils.invokeMethod(service, "applyRemorqueInput", new Contrat(), remorque, input);

        assertThat(remorque.getMarque()).isSameAs(existing);
        verify(marqueRepository, never()).save(any());
    }

    @Test
    void resolvesSelectedBrandByIdWithoutCreatingADuplicate() {
        var input = new CreateContratRequest.RemorqueInput();
        input.setMarqueId(17L);
        Marque existing = Marque.builder().libelle("KRONE").build();
        existing.setId(17L);
        when(marqueRepository.findById(17L)).thenReturn(Optional.of(existing));
        Remorque remorque = new Remorque();

        ReflectionTestUtils.invokeMethod(service, "applyRemorqueInput", new Contrat(), remorque, input);

        assertThat(remorque.getMarque()).isSameAs(existing);
        verify(marqueRepository, never()).save(any());
    }

    @Test
    void customBrandPreviewDoesNotCreateReferenceData() {
        var input = new CreateContratRequest.RemorqueInput();
        input.setMarqueLibelle("KRONE");
        var request = new CreateContratRequest();
        request.setRemorques(List.of(input));
        when(marqueRepository.findByLibelleIgnoreCase("KRONE")).thenReturn(Optional.empty());

        List<Remorque> preview = ReflectionTestUtils.invokeMethod(service, "buildRemorquesPreview",
                request, new Contrat(), null, LocalDate.of(2027, 1, 1), LocalDate.of(2027, 12, 31));

        assertThat(preview).hasSize(1);
        assertThat(preview.get(0).getMarque().getLibelle()).isEqualTo("KRONE");
        assertThat(preview.get(0).getMarque().getId()).isNull();
        verify(marqueRepository, never()).save(any());
    }
}
