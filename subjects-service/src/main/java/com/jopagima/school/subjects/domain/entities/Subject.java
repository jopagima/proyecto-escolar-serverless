package com.jopagima.school.subjects.domain.entities;

import com.jopagima.school.commons.domain.Id;
import com.jopagima.school.commons.domain.ValidationError;

/**
 * Subject
 */
public class Subject {
    private final String name;
    private final Id id;

    private Subject(String name, Id id) {
        this.name = name;
        this.id = id;
    }
    
    public static Subject create(String name) {
        if (name == null || name.isBlank()) {
            throw ValidationError.create("name cannot be blank");
        }
        Id id = Id.generateUniqueIdentifier();
        return new Subject(name, id);
    }

    public String getName() {
        return name;
    }
    public Id getId() {
        return id;
    }

}
