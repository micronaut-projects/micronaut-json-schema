package io.micronaut.jsonschema.test

import io.micronaut.jsonschema.JsonSchema
import io.micronaut.serde.annotation.Serdeable
import org.jspecify.annotations.Nullable

/** A red-winged blackbird. */
// tag::clazz[]
@JsonSchema(
  title = "RedWingedBlackbird", // <1>
  description = "A species of blackbird with red wings",
  uri = "/red-winged-blackbird" // <2>
)
@Serdeable
case class RWBlackbird(
    name: String,
    @Nullable wingSpan: java.lang.Double = null
)
// end::clazz[]
