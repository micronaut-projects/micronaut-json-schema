package io.micronaut.jsonschema.configuration.validator;

import io.micronaut.context.annotation.Requires;
import jakarta.inject.Singleton;

@Singleton
@Requires(env = "di-validator-test")
@Requires(property = "spec.name", value = "bean-lookup-condition")
@Requires(condition = FixtureBeanLookupCondition.class)
public final class FixtureBeanLookupConditionBean {
    FixtureBeanLookupConditionBean(FixtureBeanLookupConditionSettings settings) {
    }
}
