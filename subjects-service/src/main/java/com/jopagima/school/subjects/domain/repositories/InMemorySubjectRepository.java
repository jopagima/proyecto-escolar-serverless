package com.jopagima.school.subjects.domain.repositories;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.jopagima.school.commons.domain.DomainError;
import com.jopagima.school.commons.domain.Id;
import com.jopagima.school.subjects.domain.entities.Subject;


public class InMemorySubjectRepository implements SubjectRepository {

    private final List<Subject> subjects = new ArrayList<>();

    @Override
    public void save(Subject subject) {
        if(findById(subject.getId()).isPresent()) {
            throw DomainError.createAlreadyExists("Subject with ID " + subject.getId() + " already exists");
        }
        subjects.add(subject);
    }

    @Override
    public Optional<Subject> findById(Id id) {
        return subjects.stream()
                .filter(subject -> subject.getId().equals(id))
                .findFirst();
    }

}
