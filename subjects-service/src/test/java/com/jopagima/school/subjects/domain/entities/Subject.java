package com.jopagima.school.subjects.domain.entities;

import com.jopagima.school.commons.domain.Id;

/**
 * Subject
 */
public class Subject {
    private final String name;
    private final Id id;

    private Subject(String name) {
        this.name = name;
        this.id = Id.generateUniqueIdentifier();
    }
    public static Subject create(String name) {
        return new Subject(name);
    }

    public String getName() {
        return name;
    }
    public Id getId() {
        return id;
    }

}
