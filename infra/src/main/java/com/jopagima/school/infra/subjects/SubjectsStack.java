package com.jopagima.school.infra.subjects;


import software.amazon.awscdk.Stack;
import software.amazon.awscdk.StackProps;
import software.constructs.Construct;

/**
 * composition root of the Subjects bounded context
 */
public class SubjectsStack extends Stack {

    public SubjectsStack(final Construct scope, final String id, final StackProps props) {
        super(scope, id, props);
        new SubjectsTableConstruct(this, "SubjectsTable");
    }

}
