package com.assurance.service;

import com.assurance.dto.request.UpsertAgenceRequest.CompanyAssignment;
import com.assurance.entity.Agence;
import com.assurance.entity.AgenceCompagnieAssurance;
import com.assurance.entity.CompagnieAssurance;
import com.assurance.exception.BadRequestException;
import com.assurance.repository.AgenceCompagnieAssistanceRepository;
import com.assurance.repository.AgenceCompagnieAssuranceRepository;
import com.assurance.repository.CompagnieAssistanceRepository;
import com.assurance.repository.CompagnieAssuranceRepository;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class AgencyCompanyServiceTest {
    private final CompagnieAssuranceRepository companies = mock(CompagnieAssuranceRepository.class);
    private final AgenceCompagnieAssuranceRepository links = mock(AgenceCompagnieAssuranceRepository.class);
    private final AgencyCompanyService service = new AgencyCompanyService(mock(CatalogueActivityService.class),
            companies, mock(CompagnieAssistanceRepository.class), links, mock(AgenceCompagnieAssistanceRepository.class));

    @Test
    void removingAccessPreservesTheAgencyCodeAndEmptyCodeDoesNotRevokeAccess() {
        var agency = new Agence();
        agency.setId(7L);
        var company = CompagnieAssurance.builder().nom("Test").actif(true).build();
        company.setId(3L);
        var link = AgenceCompagnieAssurance.builder().agence(agency).compagnieAssurance(company)
                .codeIntermediaire("ABC").build();
        link.setId(8L);
        when(companies.findById(3L)).thenReturn(Optional.of(company));
        when(links.findByAgenceIdAndCompagnieAssuranceId(7L, 3L)).thenReturn(Optional.of(link));

        service.apply(agency, List.of(new CompanyAssignment(false, 3L, false, null)));
        assertThat(link.getActif()).isFalse();
        assertThat(link.getCodeIntermediaire()).isEqualTo("ABC");
        service.apply(agency, List.of(new CompanyAssignment(false, 3L, true, " ")));
        assertThat(link.getActif()).isTrue();
        assertThat(link.getCodeIntermediaire()).isNull();
        verify(links, times(2)).save(link);
    }

    @Test
    void rejectsInactiveCompany() {
        when(companies.findById(3L)).thenReturn(Optional.of(CompagnieAssurance.builder().actif(false).build()));
        assertThatThrownBy(() -> service.apply(new Agence(), List.of(new CompanyAssignment(false, 3L, true, null))))
                .isInstanceOf(BadRequestException.class);
        verify(links, never()).save(any());
    }
}
