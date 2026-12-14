package com.idleinventory.application;

import java.util.Optional;
import java.util.UUID;

import com.idleinventory.application.port.in.AdventurerView;
import com.idleinventory.application.port.in.CreateAdventurerUseCase;
import com.idleinventory.application.port.in.GetAdventurerUseCase;
import com.idleinventory.application.port.out.AdventurerRepository;
import com.idleinventory.domain.Adventurer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class AdventurerServiceTest {

    private final AdventurerRepository repository = mock(AdventurerRepository.class);
    private final AdventurerService service = new AdventurerService(repository);

    @Test
    void createsAndRegistersAdventurerThroughInputPort() {
        var id = UUID.randomUUID();
        CreateAdventurerUseCase useCase = service;

        var result = useCase.create(id, "Ada");

        assertThat(result).isEqualTo(new AdventurerView(id, "Ada"));
        var captured = ArgumentCaptor.forClass(Adventurer.class);
        verify(repository).register(captured.capture());
        assertThat(captured.getValue().id()).isEqualTo(id);
        assertThat(captured.getValue().name()).isEqualTo("Ada");
        assertThat(captured.getValue().materialQuantity("ORE")).isZero();
        verifyNoMoreInteractions(repository);
    }

    @Test
    void queriesThroughInputPortReturningImmutableView() {
        var id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.of(new Adventurer(id, "Ada")));
        GetAdventurerUseCase useCase = service;

        assertThat(useCase.get(id)).isEqualTo(new AdventurerView(id, "Ada"));
    }

    @Test
    void rejectsNullIdWithoutAccessingRepository() {
        assertThatThrownBy(() -> service.create(null, "Ada")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.get(null)).isInstanceOf(IllegalArgumentException.class);

        verifyNoInteractions(repository);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t", "\n"})
    void rejectsInvalidNamesBeforeRegistering(String name) {
        assertThatThrownBy(() -> service.create(UUID.randomUUID(), name))
                .isInstanceOf(IllegalArgumentException.class);

        verifyNoInteractions(repository);
    }

    @Test
    void reportsMissingAdventurer() {
        var id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(id))
                .isInstanceOf(AdventurerNotFoundException.class)
                .hasMessageContaining(id.toString());
    }

    @Test
    void delegatesDuplicateProtectionToRegistrationOperation() {
        var id = UUID.randomUUID();
        doThrow(new AdventurerAlreadyExistsException(id)).when(repository).register(any(Adventurer.class));

        assertThatThrownBy(() -> service.create(id, "Ada"))
                .isInstanceOf(AdventurerAlreadyExistsException.class);

        verify(repository).register(any(Adventurer.class));
        verifyNoMoreInteractions(repository);
    }
}
