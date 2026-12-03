package com.jopagima.school.subjects.domain.entities;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import com.jopagima.school.commons.domain.Id;
import com.jopagima.school.commons.domain.ValidationError;

public class SubjectTest {
    @Test 
    void createsSubjectWithGeneratedAndGivenName() {
        Subject subject = Subject.create("Mathematics");
        assertNotNull(subject.getId());
        assertEquals("Mathematics", subject.getName());
    }

    @Test
    void failsToCreateSubjectWithBlankName() {
        ValidationError error = assertThrows(ValidationError.class, () -> Subject.create("  "));
        assertEquals("name cannot be blank", error.getMessage());
    }
    
    @Test
    void failsToCreateSubjectWithNullName() {
        ValidationError error = assertThrows(ValidationError.class, () -> Subject.create(null));
        assertEquals("name cannot be blank", error.getMessage());
    }

    @Test
    void reconstitutesSubjectKeepingGivenIdAndName() {
        Id id = Id.generateUniqueIdentifier();
        Subject subject = Subject.reconstitute(id, "Mathematics");
        assertEquals(id, subject.getId());
        assertEquals("Mathematics", subject.getName());
    }    

}
