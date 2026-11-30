package com.jopagima.school.subjects.domain.entities;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;

public class SubjectTest {
    @Test 
    void createsSubjectWithGeneratedAndGivenName() {
        Subject subject = Subject.create("Mathematics");
        assertNotNull(subject.getId());
        assertEquals("Mathematics", subject.getName());
    }

}
