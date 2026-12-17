package io.micronaut.jsonschema.configuration.validator;

import io.micronaut.context.BeanContext;
import io.micronaut.context.condition.Condition;
import io.micronaut.context.condition.ConditionContext;

/**
 * A condition that looks up a bean, so it can only be evaluated once the context is running.
 */
public final class FixtureBeanLookupCondition implements Condition {
    @Override
    public boolean matches(ConditionContext context) {
        return context.getBeanContext() instanceof BeanContext beanContext
            && beanContext.findBean(FixtureBeanLookupConditionSettings.class).isPresent();
    }
}
