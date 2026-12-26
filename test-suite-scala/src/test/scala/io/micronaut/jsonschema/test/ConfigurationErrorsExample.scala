package io.micronaut.jsonschema.test

import io.micronaut.jsonschema.configuration.validator.ConfigurationErrors
import jakarta.inject.Singleton

@Singleton
class ConfigurationErrorsExample(configurationErrors: ConfigurationErrors):

  // tag::runtime-api[]
  def logConfigurationErrors(): Unit =
    configurationErrors.getCurrentErrors.forEach(println(_))
  // end::runtime-api[]
