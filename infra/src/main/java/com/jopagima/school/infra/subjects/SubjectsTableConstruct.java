package com.jopagima.school.infra.subjects;

import software.amazon.awscdk.services.dynamodb.Attribute;
import software.amazon.awscdk.services.dynamodb.AttributeType;
import software.amazon.awscdk.services.dynamodb.BillingMode;
import software.amazon.awscdk.services.dynamodb.Table;
import software.constructs.Construct;

/**
 * SubjectsTableConstruct
 */
public class SubjectsTableConstruct extends Construct {
    
    private static final String TABLE_NAME = "SubjectsTable";
    private Table table;
    

    public SubjectsTableConstruct(final Construct scope, final String id) {
        super(scope, id);

        this.table = Table.Builder.create(this, id)
            .tableName(TABLE_NAME)
            .billingMode(BillingMode.PAY_PER_REQUEST)
            .partitionKey(Attribute.builder()
                .name("PK")
                .type(AttributeType.STRING)
                .build())
            .sortKey(Attribute.builder()
                .name("SK")
                .type(AttributeType.STRING)
                .build())
            .build();        
    }

    public Table getTable() {
        return table;
    }
}
