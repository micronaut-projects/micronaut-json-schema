package io.micronaut.jsonschema.test

import io.micronaut.http.client.HttpClient
import io.micronaut.http.client.annotation.Client
import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@MicronautTest
class ServingSchemasTest(@Client("/") client: HttpClient):

  @Test
  def testGetSchemas(): Unit =
    val llama = client.toBlocking.retrieve("/schemas/llama.schema.json")
    assertTrue(llama.contains("A llama."))

    val blackbird = client.toBlocking.retrieve("/schemas/red-winged-blackbird.schema.json")
    assertTrue(blackbird.contains("A species of blackbird with red wings"))
