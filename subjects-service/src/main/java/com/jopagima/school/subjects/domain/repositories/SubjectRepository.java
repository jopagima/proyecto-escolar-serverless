package com.jopagima.school.subjects.domain.repositories;

import java.util.Optional;

import com.jopagima.school.commons.domain.Id;
import com.jopagima.school.subjects.domain.entities.Subject;

public interface SubjectRepository {

    void save(Subject subject);

    Optional<Subject> findById(Id id);

}