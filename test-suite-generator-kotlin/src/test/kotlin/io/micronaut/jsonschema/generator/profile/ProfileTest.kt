package io.micronaut.jsonschema.generator.profile

import io.micronaut.serde.ObjectMapper
import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.util.UUID

@MicronautTest(startApplication = false)
class ProfileTest(private val objectMapper: ObjectMapper) {

    private val uuid = UUID(0, 1)

    @Test
    fun absentAndNullValuesAreNull() {
        val profile = objectMapper.readValue("""{"id": "$uuid", "name": "Ann", "nickname": null}""", Profile::class.java)!!

        // these only compile when the types are not nullable
        val id: UUID = profile.id
        val name: String = profile.name
        assertEquals(uuid, id)
        assertEquals("Ann", name)
        assertNull(profile.nickname)
        assertNull(profile.age)
        assertNull(profile.parent)
        assertNull(profile.tags)
        assertNull(profile.address)
    }

    @Test
    fun nullableTypesAcceptNullAndValues() {
        val parent = Profile(uuid, "Ann", null, null, null, listOf("a", null), Profile.Address("Main Street", "Basel"), mapOf("k" to Profile.ValuesItemItem("a")), mapOf("k" to Profile.ValuesItemItemItem("b")), Profile.ListItem("Home"), listOf(Profile.ListItemItem("Side Street", "Bern")))
        val profile = Profile(uuid, "Bob", "B", 4, parent, null, null, null, null, null, null)

        assertEquals(profile, objectMapper.readValue(objectMapper.writeValueAsString(profile), Profile::class.java))
    }
}
