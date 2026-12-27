package br.edu.ufape.enzitech.service;

import br.edu.ufape.enzitech.dto.request.ExperimentEnzymeRequestDTO;
import br.edu.ufape.enzitech.dto.request.ExperimentRequestDTO;
import br.edu.ufape.enzitech.model.Enzyme;
import br.edu.ufape.enzitech.model.Experiment;
import br.edu.ufape.enzitech.model.ExperimentEnzyme;
import br.edu.ufape.enzitech.model.ExperimentTreatment;
import br.edu.ufape.enzitech.model.Treatment;
import br.edu.ufape.enzitech.model.User;
import br.edu.ufape.enzitech.repository.EnzymeRepository;
import br.edu.ufape.enzitech.repository.ExperimentEnzymeRepository;
import br.edu.ufape.enzitech.repository.ExperimentRepository;
import br.edu.ufape.enzitech.repository.ExperimentTreatmentRepository;
import br.edu.ufape.enzitech.repository.ResultExperimentRepository;
import br.edu.ufape.enzitech.repository.TreatmentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExperimentUpdateTest {

    @Mock private ExperimentRepository experimentRepository;
    @Mock private TreatmentRepository treatmentRepository;
    @Mock private EnzymeRepository enzymeRepository;
    @Mock private ExperimentEnzymeRepository experimentEnzymeRepository;
    @Mock private ExperimentTreatmentRepository experimentTreatmentRepository;
    @Mock private ResultExperimentRepository resultExperimentRepository;
    @Mock private ResultSignatureService resultSignatureService;

    private final User owner = new User();
    private final Experiment experiment = new Experiment();
    private final ExperimentTreatment linkedTreatment = new ExperimentTreatment();
    private final ExperimentTreatment orphanTreatment = new ExperimentTreatment();
    private final ExperimentEnzyme linkedEnzyme = new ExperimentEnzyme();
    private final ExperimentEnzyme orphanEnzyme = new ExperimentEnzyme();

    @BeforeEach
    void setUp() {
        owner.setId(UUID.randomUUID());
        experiment.setId(UUID.randomUUID());
        experiment.setUser(owner);

        Treatment treatment = new Treatment();
        treatment.setId(UUID.randomUUID());
        linkedTreatment.setId(UUID.randomUUID());
        linkedTreatment.setSourceTreatment(treatment);
        orphanTreatment.setId(UUID.randomUUID());

        Enzyme enzyme = new Enzyme();
        enzyme.setId(UUID.randomUUID());
        linkedEnzyme.setId(UUID.randomUUID());
        linkedEnzyme.setEnzyme(enzyme);
        orphanEnzyme.setId(UUID.randomUUID());

        when(experimentRepository.findById(experiment.getId())).thenReturn(Optional.of(experiment));
        when(experimentTreatmentRepository.findByExperimentId(experiment.getId()))
                .thenReturn(List.of(linkedTreatment, orphanTreatment));
        when(experimentEnzymeRepository.findByExperimentId(experiment.getId()))
                .thenReturn(List.of(linkedEnzyme, orphanEnzyme));
    }

    @Test
    void keepsItemsWhoseSourceWasDeletedWhenSentByTheirOwnId() {
        update(List.of(linkedTreatment.getSourceTreatment().getId(), orphanTreatment.getId()),
                List.of(linkedEnzyme.getEnzyme().getId(), orphanEnzyme.getId()));

        verify(experimentTreatmentRepository, never()).delete(any());
        verify(experimentEnzymeRepository, never()).delete(any());
        verify(resultExperimentRepository, never()).deleteAll(any());
        verify(experimentTreatmentRepository, never()).save(any());
        assertThat(orphanTreatment.getActive()).isTrue();
        assertThat(orphanEnzyme.getActive()).isTrue();
        assertThat(orphanEnzyme.getDuration()).isEqualTo(2.0);
    }

    @Test
    void removesItemsLeftOutOfTheRequest() {
        update(List.of(linkedTreatment.getSourceTreatment().getId()), List.of(linkedEnzyme.getEnzyme().getId()));

        verify(experimentTreatmentRepository).delete(orphanTreatment);
        verify(experimentEnzymeRepository).delete(orphanEnzyme);
        verify(experimentTreatmentRepository, never()).delete(linkedTreatment);
        verify(experimentEnzymeRepository, never()).delete(linkedEnzyme);
    }

    private void update(List<UUID> treatmentIds, List<UUID> enzymeIds) {
        ExperimentService service = new ExperimentService(experimentRepository, treatmentRepository, enzymeRepository,
                experimentEnzymeRepository, experimentTreatmentRepository, resultExperimentRepository,
                resultSignatureService);
        List<ExperimentEnzymeRequestDTO> configs = enzymeIds.stream()
                .map(id -> new ExperimentEnzymeRequestDTO(id, 1.0, 1.0, 2.0, 1.0, 1.0, 1.0))
                .toList();
        service.update(experiment.getId(), new ExperimentRequestDTO("Exp", "Desc", 1, treatmentIds, configs), owner);
    }
}
