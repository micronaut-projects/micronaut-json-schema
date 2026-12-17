package io.micronaut.jsonschema.configuration.validator;

import io.micronaut.context.annotation.Context;
import io.micronaut.context.annotation.Requires;

@Context
@Requires(env = "di-validator-test")
@Requires(property = "spec.name", value = "bean-lookup-condition")
@Requires(condition = FixtureBeanLookupCondition.class)
public final class FixtureBeanLookupConditionBean {
    FixtureBeanLookupConditionBean(FixtureBeanLookupConditionSettings settings) {
    }
}
