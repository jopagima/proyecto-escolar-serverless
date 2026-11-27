package com.jopagima.school.infra.pipeline;

import javax.security.auth.Subject;

import com.jopagima.school.infra.students.StudentsStack;
import com.jopagima.school.infra.subjects.SubjectsStack;

import software.amazon.awscdk.Stage;
import software.amazon.awscdk.StageProps;
import software.constructs.Construct;

/**
 * Groups every bounded-context stack that must be deployed together as one pipeline
 * run. 
 */
public class SchoolServerlessStage extends Stage {

    public SchoolServerlessStage(final Construct scope, final String id) {
        this(scope, id, null);
    }

    public SchoolServerlessStage(final Construct scope, final String id, final StageProps props) {
        super(scope, id, props);

        
        new StudentsStack(this, "StudentsStack", null);
        new SubjectsStack(this, "SubjectsStack", null);
    }

}
