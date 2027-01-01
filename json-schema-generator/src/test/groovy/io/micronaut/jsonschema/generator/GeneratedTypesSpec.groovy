package io.micronaut.jsonschema.generator

import com.sun.net.httpserver.HttpServer
import io.micronaut.jsonschema.generator.aggregator.TypeAggregator
import io.micronaut.jsonschema.generator.loaders.StreamLoader
import io.micronaut.jsonschema.generator.loaders.UrlLoader
import io.micronaut.jsonschema.generator.utils.SourceGeneratorConfigBuilder
import spock.lang.Specification
import spock.lang.TempDir

import java.nio.file.Files
import java.nio.file.Path

/**
 * Checks all the types that are generated from a schema, rather than only the top level type.
 */
class GeneratedTypesSpec extends Specification {

    @TempDir
    Path output

    def cleanup() {
        SourceGenerator.setInputFileName(null)
    }

    void "allOf keeps its own properties next to those of a definition"() {
        when:
        def types = generate('''
        {
          "title": "Example",
          "allOf": [
            {"type": "object", "properties": {"regularProp": {"type": "string"}}},
            {"$ref": "#/$defs/obj"}
          ],
          "$defs": {
            "obj": {"type": "object", "properties": {"defsProp": {"type": "string"}}, "required": ["defsProp"]}
          }
        }''', outputFileName)

        then:
        types.keySet() == ["Example", "Obj"] as Set
        types.Example.contains("record Example( String regularProp, @NotNull String defsProp )")
        types.Obj.contains("record Obj( @NotNull String defsProp )")

        where:
        outputFileName << [null, "Example"]
    }

    void "allOf combines definitions in definitions, properties and items"() {
        when:
        def types = generate('''
        {
          "title": "Example",
          "type": "object",
          "properties": {
            "both": {"$ref": "#/$defs/Both"},
            "inline": {"allOf": [{"$ref": "#/$defs/Both"}, {"properties": {"c": {"type": "string"}}}]},
            "list": {"type": "array", "items": {"allOf": [{"$ref": "#/$defs/A"}, {"$ref": "#/$defs/B"}]}},
            "stricter": {"allOf": [{"$ref": "#/$defs/A"}, {"required": ["a"]}]},
            "described": {"description": "An A", "allOf": [{"$ref": "#/$defs/A"}]}
          },
          "$defs": {
            "A": {"type": "object", "properties": {"id": {"type": "string"}, "a": {"type": "string"}}},
            "B": {"type": "object", "properties": {"id": {"type": "string", "minLength": 2}, "b": {"type": "string"}}},
            "Both": {"allOf": [{"$ref": "#/$defs/A"}, {"$ref": "#/$defs/B"}]}
          }
        }''')

        then: "a reference that stands alone keeps the type of the definition"
        types.Example.contains("Both both, Inline inline, List<ListItem> list, Stricter stricter, A described")
        types.Example.contains("record Inline( String c, @Size(min = 2) String id, String a, String b )")
        types.Example.contains("record ListItem( @Size(min = 2) String id, String a, String b )")
        types.Example.contains("record Stricter( String id, @NotNull String a )")
        types.Both.contains("record Both( @Size(min = 2) String id, String a, String b )")

        and: "the definitions are unchanged"
        types.A.contains("record A( String id, String a )")
        types.B.contains("record B( @Size(min = 2) String id, String b )")
    }

    void "allOf with definitions that refer to each other terminates"() {
        when:
        def types = generate('''
        {
          "title": "Example",
          "type": "object",
          "properties": {"a": {"$ref": "#/$defs/A"}},
          "$defs": {
            "A": {"allOf": [{"$ref": "#/$defs/B"}, {"properties": {"a": {"type": "string"}}}]},
            "B": {"allOf": [{"$ref": "#/$defs/C"}, {"properties": {"b": {"type": "string"}}}]},
            "C": {"allOf": [{"$ref": "#/$defs/A"}, {"properties": {"c": {"type": "string"}}}]}
          }
        }''')

        then:
        ["A", "B", "C"].every { type ->
            ["String a", "String b", "String c"].every { types[type].contains(it) }
        }
    }

    void "the stricter limit applies to a property in several branches"() {
        when:
        def types = generate("""
        {
          "title": "Example",
          "allOf": [${branches.join(", ")}],
          "\$defs": {"Base": {"type": "object", "properties": {"id": {"type": "string", "minLength": 3, "maxLength": 9}}}}
        }""")

        then:
        types.Example.contains("@Size(max = 7) @Size(min = 5) String id")

        where:
        branches << [
            '{"$ref": "#/$defs/Base"}',
            '{"properties": {"id": {"type": "string", "minLength": 2, "maxLength": 7}}}',
            '{"properties": {"id": {"type": "string", "minLength": 5, "maxLength": 8}}}'
        ].permutations() + [[
            '{"properties": {"id": {"type": "string", "minLength": 5, "maxLength": 8}}}',
            '{"properties": {"id": {"type": "string", "minLength": 2, "maxLength": 7}}}'
        ]]
    }

    void "a definition of a string with a format has the type of the format"() {
        when:
        def types = generate("""
        {
          "title": "Example",
          "type": "object",
          "required": ["id"],
          "properties": {"id": {"\$ref": "#/\$defs/id"}},
          "\$defs": {"id": {"type": "string", "format": "$format"}}
        }""", outputFileName)

        then:
        types.keySet() == ["Example"] as Set
        types.Example.contains("import ${type.name};")
        types.Example.contains("record Example( @NotNull ${type.simpleName} id )")

        where:
        format      | type                    | outputFileName
        "uuid"      | UUID                    | null
        "uuid"      | UUID                    | "Example"
        "date"      | java.time.LocalDate     | null
        "date-time" | java.time.ZonedDateTime | null
        "uri"       | URI                     | null
    }

    void "a definition of a nullable boolean has the type Boolean"() {
        when:
        def types = generate('''
        {
          "title": "Example",
          "type": "object",
          "properties": {"flag": {"$ref": "#/$defs/flag"}},
          "$defs": {"flag": {"type": ["boolean", "null"]}}
        }''')

        then:
        types.keySet() == ["Example"] as Set
        types.Example.contains("record Example( Boolean flag )")
    }

    void "the types of definitions are generated with an output file name"() {
        when:
        def types = generate('''
        {
          "title": "Ignored",
          "type": "object",
          "properties": {"child": {"$ref": "#/$defs/Child"}},
          "$defs": {"Child": {"type": "object", "properties": {"name": {"type": "string"}}}}
        }''', "Parent")

        then:
        types.keySet() == ["Parent", "Child"] as Set
        types.Parent.contains("record Parent( Child child )")
        types.Child.contains("record Child( String name )")
    }

    void "a definition does not replace the top level type of the same name"() {
        when:
        def types = generate('''
        {
          "title": "Example",
          "type": "object",
          "properties": {"top": {"type": "string"}, "child": {"$ref": "#/$defs/example"}},
          "$defs": {"example": {"type": "object", "properties": {"nested": {"type": "string"}}}}
        }''', outputFileName)

        then:
        types.keySet() == ["Example", "ExampleDefinition"] as Set
        types.Example.contains("record Example( String top, ExampleDefinition child )")
        types.ExampleDefinition.contains("record ExampleDefinition( String nested )")

        where:
        outputFileName << [null, "Example"]
    }

    void "definitions keep their own types when a name is taken"() {
        when:
        def types = generate('''
        {
          "title": "Example",
          "type": "object",
          "properties": {
            "a": {"$ref": "#/$defs/Example"},
            "b": {"$ref": "#/$defs/ExampleDefinition"},
            "c": {"$ref": "#/$defs/123"},
            "d": {"$ref": "#/$defs/\uD801\uDC00"}
          },
          "$defs": {
            "123": {"type": "string"},
            "\uD801\uDC00": {"type": "string"},
            "Example": {"type": "object", "properties": {"x": {"type": "string"}}},
            "ExampleDefinition": {"type": "object", "properties": {"y": {"type": "string"}}}
          }
        }''')

        then:
        types.keySet() == ["Example", "ExampleDefinition", "ExampleDefinitionDefinition"] as Set
        types.Example.contains("record Example( ExampleDefinitionDefinition a, ExampleDefinition b, String c, String d )")
        types.ExampleDefinitionDefinition.contains("( String x )")
        types.ExampleDefinition.contains("( String y )")
    }

    void "a name with a letter of any alphabet has a class name"() {
        expect: "no file is generated, because not every file system accepts the name"
        TypeAggregator.hasClassName(name) == (className != null)
        className == null || TypeAggregator.getClassName(name) == className

        where:
        name     | className
        "\u0394" | "\u0394"
        "\uD801\uDC28" | "\uD801\uDC28"
        "_item"  | "Item"
        "1st"    | "St"
        "123"    | null
        "_1"     | null
    }

    void "allOf stays a reference when an included definition refers to another document"() {
        given:
        def url = "https://example.com/external.schema.json"
        def schema = new StreamLoader(new ByteArrayInputStream("""
        {
          "title": "Example",
          "type": "object",
          "\$defs": {
            "Strict": {"allOf": [{"\$ref": "$url#/\$defs/Inner"}, {"required": ["x"]}]},
            "Derived": {"allOf": [{"\$ref": "#/\$defs/Strict"}, {"properties": {"y": {"type": "string"}}}]}
          }
        }""".bytes)).load()

        when:
        SchemaReferenceCompositionSupport.composeLocalAllOfReferences(schema)

        then:
        schema.get$defs().Derived.get$ref() == '#/$defs/Strict'
        schema.get$defs().Strict.get$ref() == "$url#/\$defs/Inner"
    }

    void "the output file name does not name the types of an input folder"() {
        given:
        def input = Files.createDirectory(output.resolve("input"))
        Files.writeString(input.resolve("a.schema.json"), '''
        {
          "title": "Example",
          "type": "object",
          "properties": {"top": {"type": "string"}, "child": {"$ref": "#/$defs/example"}},
          "$defs": {"example": {"type": "object", "properties": {"nested": {"type": "string"}}}}
        }''')

        when:
        new SourceGenerator("JAVA").generate(new SourceGeneratorConfigBuilder()
            .withInputFolder(input)
            .withOutputFolder(output)
            .withOutputFileName("Other")
            .withOutputPackageName("example")
            .build())

        then:
        Files.readString(output.resolve("example/Example.java")).contains("String top")
        Files.readString(output.resolve("example/ExampleDefinition.java")).contains("String nested")
    }

    void "the items of a list do not take the name of the type of another property"() {
        when:
        def types = generate('''
        {
          "title": "Example",
          "type": "object",
          "properties": {
            "list": {"type": "array", "items": {"type": "object", "properties": {"x": {"type": "string"}}}},
            "$sibling": {"type": "object", "properties": {"y": {"type": "string"}}},
            "values": {"type": "object", "additionalProperties": {"type": "object", "properties": {"v": {"type": "string"}}}},
            "valuesItem": {"type": "object", "additionalProperties": {"type": "object", "properties": {"w": {"type": "string"}}}}
          }
        }'''.replace('$sibling', sibling))

        then:
        types.Example.contains("List<ListItemItem> list, ")
        types.Example.contains("ListItem $sibling, Map<String, ValuesItemItem> values, Map<String, ValuesItemItemItem> valuesItem )")
        types.Example.contains("record ValuesItemItem( String v )")
        types.Example.contains("record ValuesItemItemItem( String w )")
        types.Example.contains("record ListItemItem( String x )")
        types.Example.contains("record ListItem( String y )")

        where:
        sibling << ["listItem", "_listItem"]
    }

    void "allOf keeps what an included definition requires"() {
        when:
        def types = generate("""
        {
          "title": "Example",
          "type": "object",
          "\$defs": {${definitions.join(", ")}}
        }""")

        then:
        types.Strict.contains("record Strict( @NotNull String id )")
        types.Derived.contains("record Derived( String name, @NotNull String id )")

        where:
        definitions << [
            '"Base": {"type": "object", "properties": {"id": {"type": "string"}}}',
            '"Strict": {"allOf": [{"$ref": "#/$defs/Base"}, {"required": ["id"]}]}',
            '"Derived": {"allOf": [{"$ref": "#/$defs/Strict"}, {"properties": {"name": {"type": "string"}}}]}'
        ].permutations()
    }

    void "an output file name is enough for an input file without extension"() {
        given:
        def input = Files.writeString(output.resolve("schema"), '{"type": "object", "properties": {"name": {"type": "string"}}}')

        when:
        SourceGenerator.setInputFileName(null)
        def generated = new SourceGenerator("JAVA").generate(new SourceGeneratorConfigBuilder()
            .withJsonFile(input.toFile())
            .withOutputFolder(output)
            .withOutputFileName("Person")
            .withOutputPackageName("example")
            .build())

        then:
        generated.name == "Person.java"
    }

    void "a definition can refer to a definition that follows it"() {
        when:
        def types = generate("""
        {
          "title": "Example",
          "type": "object",
          "properties": {"value": {"\$ref": "#/\$defs/first"}},
          "\$defs": {
            "first": $definition,
            "second": {"type": "object", "properties": {"name": {"type": "string"}}}
          }
        }""", outputFileName)

        then:
        types.keySet() == ["Example", "Second"] as Set
        types.Example.contains("record Example( $type value )")

        where:
        definition                                                     | type           | outputFileName
        '{"type": "array", "items": {"$ref": "#/$defs/second"}}'       | "List<Second>" | null
        '{"type": "array", "items": {"$ref": "#/$defs/second"}}'       | "List<Second>" | "Example"
        '{"anyOf": [{"$ref": "#/$defs/second"}, {"type": "null"}]}'    | "Second"       | null
    }

    void "an unused definition of an external reference does not fail the generation"() {
        when:
        def types = generate('''
        {
          "title": "Example",
          "type": "object",
          "properties": {"name": {"type": "string"}},
          "$defs": {"external": {"$ref": "https://example.com/external.schema.json"}}
        }''', outputFileName)

        then:
        types.keySet() == ["Example"] as Set

        where:
        outputFileName << [null, "Example"]
    }

    void "a referenced schema does not take the output file name"() {
        given:
        def server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/other.schema.json") { exchange ->
            def body = '{"title": "Other", "type": "object", "properties": {"$schema": {"type": "string"}, "name": {"type": "string"}}, "$defs": {"Inner": {"type": "object", "properties": {"x": {"type": "string"}}}}}'.bytes
            exchange.sendResponseHeaders(200, body.length)
            exchange.responseBody.withCloseable { it.write(body) }
        }
        server.start()
        def url = "http://127.0.0.1:${server.address.port}/other.schema.json"
        def patterns = UrlLoader.allowedUrlPatterns
        UrlLoader.addAllowedUrlPattern('^http://127\\.0\\.0\\.1:.*')

        when:
        def types = generate("""
        {
          "title": "Ignored",
          "type": "object",
          "properties": {"inner": {"\$ref": "$url#/\$defs/Inner"}}
        }""", "Example")

        then:
        types.keySet() == ["Example", "Other", "Inner"] as Set
        types.Example.contains("record Example( Inner inner )")

        cleanup:
        UrlLoader.setAllowedUrlPatterns(patterns)
        server.stop(0)
    }

    void "Kotlin properties that can be absent or null have nullable types"() {
        when:
        def types = generate('''
        {
          "title": "Example",
          "type": "object",
          "required": ["text", "number", "nullableText", "nullableNumber", "nullableRef", "nullableDef", "nullableObject", "list", "map", "self"],
          "properties": {
            "text": {"type": "string"},
            "number": {"type": "integer"},
            "nullableText": {"type": ["string", "null"]},
            "nullableNumber": {"type": ["integer", "null"]},
            "nullableRef": {"anyOf": [{"$ref": "#/$defs/Child"}, {"type": "null"}]},
            "nullableDef": {"$ref": "#/$defs/Alias"},
            "nullableObject": {"$ref": "#/$defs/NullableChild"},
            "list": {"type": "array", "items": {"type": ["string", "null"]}},
            "map": {"type": "object", "additionalProperties": {"type": ["integer", "null"]}},
            "self": {"$ref": "#"},
            "optionalText": {"type": "string", "minLength": 1},
            "optionalNumber": {"type": "integer"},
            "optionalNotNull": {"type": "string", "nullable": false},
            "optionalChild": {"$ref": "#/$defs/Child"},
            "optionalShort": {"$ref": "#/$defs/Short"},
            "optionalList": {"type": "array", "items": {"type": "string"}},
            "optionalSelf": {"$ref": "#"}
          },
          "$defs": {
            "Alias": {"type": ["string", "null"]},
            "Short": {"type": "string", "maxLength": 3},
            "Child": {"type": "object", "properties": {"name": {"type": "string"}}},
            "NullableChild": {"type": ["object", "null"], "properties": {"name": {"type": "string"}}}
          }
        }''', null, "KOTLIN")

        then:
        types.Child.contains("val name: String?")
        verifyAll(types.Example) {
            it.contains("val text: String,")
            it.contains("val number: Int,")
            it.contains("val nullableText: String?,")
            it.contains("val nullableNumber: Int?,")
            it.contains("val nullableRef: Child?,")
            it.contains("val nullableDef: String?,")
            it.contains("val nullableObject: NullableChild?,")
            it.contains("val list: List<String?>,")
            it.contains("val map: Map<String, Int?>,")
            it.contains("val self: Example,")
            it.contains("val optionalText: @Size(min = 1) String?,")
            it.contains("val optionalNumber: Int?,")
            it.contains("val optionalNotNull: String,")
            it.contains("val optionalChild: Child?,")
            it.contains("val optionalShort: @Size(max = 3) String?,")
            it.contains("val optionalList: List<String>?,")
            it.contains("val optionalSelf: Example?,")
            !it.contains("NotNull ")
            !it.contains("Nullable ")
        }
    }

    private Map<String, String> generate(String schema, String outputFileName = null, String language = "JAVA") {
        SourceGenerator.setInputFileName(null)
        new SourceGenerator(language).generate(new SourceGeneratorConfigBuilder()
            .withInputStream(new ByteArrayInputStream(schema.getBytes("UTF-8")))
            .withOutputFolder(output)
            .withOutputFileName(outputFileName)
            .withOutputPackageName("example")
            .build())
        Files.list(output.resolve("example")).withCloseable { files ->
            files.toList().collectEntries {
                String name = it.fileName.toString()
                [name.take(name.indexOf('.')), Files.readString(it).replaceAll(/\s+/, " ")]
            }
        }
    }
}
