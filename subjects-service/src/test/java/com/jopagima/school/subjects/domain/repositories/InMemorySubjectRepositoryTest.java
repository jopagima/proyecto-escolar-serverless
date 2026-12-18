package com.jopagima.school.subjects.domain.repositories;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.jopagima.school.commons.domain.DomainError;
import com.jopagima.school.commons.domain.Id;
import com.jopagima.school.subjects.domain.entities.Subject;

public class InMemorySubjectRepositoryTest {
    @Test
    void findSavedSubjectById() {
        Subject subject = Subject.create("Math");
        SubjectRepository repository = new InMemorySubjectRepository();
        repository.save(subject);

        Optional<Subject> foundSubject = repository.findById(subject.getId());
        assertTrue(foundSubject.isPresent());
        assertEquals(subject.getName(), foundSubject.get().getName());
    }

    @Test
    void returnsEmptyWhenSubjectDoesNotExist() {
        SubjectRepository repository = new InMemorySubjectRepository();
        repository.save(Subject.create("Math"));
        Optional<Subject> foundSubject = repository.findById(Id.generateUniqueIdentifier());
        assertTrue(foundSubject.isEmpty());
    }

    @Test
    void failsToSaveSubjectWhenIdAlreadyExists() {
        SubjectRepository repository = new InMemorySubjectRepository();
        Subject subject = Subject.create("Math");
        repository.save(subject);
        
        Subject sameId = Subject.reconstitute(subject.getId(), "Science");
        assertThrows(DomainError.class, () -> repository.save(sameId));
    }


}
