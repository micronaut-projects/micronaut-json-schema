package io.micronaut.jsonschema.configuration.validator;

import io.micronaut.context.annotation.Context;
import io.micronaut.context.annotation.Requires;

@Context
@Requires(env = "di-validator-test")
@Requires(property = "spec.name", value = "bean-lookup-condition")
public final class FixtureBeanLookupConditionConsumer {
    FixtureBeanLookupConditionConsumer(FixtureBeanLookupConditionBean bean, FixtureMissingDependency missingDependency) {
    }
}
