package io.micronaut.jsonschema.test

import io.micronaut.jsonschema.configuration.validator.{ConfigurationError, ConfigurationRule, ConfigurationValidationContext}

import java.util

class ConfigurationRuleExample extends ConfigurationRule:

  // tag::rule[]

  override def supportsPrefix(prefix: String): Boolean =
    prefix == "jpa.default.properties"

  override def validate(context: ConfigurationValidationContext): util.Set[ConfigurationError] =
    val errors = util.LinkedHashSet[ConfigurationError]()

    if !context.environment.containsProperty("datasources.default.url") then
      errors.add(
        ConfigurationError
          .builder("datasources.default.url", "Required when jpa.default.properties is set")
          .build()
      )

    errors
  // end::rule[]
