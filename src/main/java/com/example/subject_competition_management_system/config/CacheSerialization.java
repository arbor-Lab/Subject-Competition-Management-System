package com.example.subject_competition_management_system.config;

import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.core.type.WritableTypeId;
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.deser.std.StdDeserializer;
import com.fasterxml.jackson.databind.jsontype.impl.LaissezFaireSubTypeValidator;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.ser.std.StdSerializer;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.io.IOException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Redis 缓存值的 JSON 序列化方案。
 *
 * <p>为什么不用默认的 {@code GenericJackson2JsonRedisSerializer()}：</p>
 * <ul>
 *   <li>默认 ObjectMapper 不注册 {@link JavaTimeModule}，缓存里含 {@link LocalDateTime} 的 DTO
 *       会在反序列化时抛 {@code InvalidDefinitionException}；</li>
 *   <li>Spring Data 的 {@link PageImpl} 没有 Jackson 可用的构造器，开启默认类型信息后
 *       序列化能过、反序列化必失败（{@code Cannot construct instance of PageImpl}）。</li>
 * </ul>
 * <p>缓存值请使用可变集合实现（ArrayList / HashMap）：{@code List.of()} 等不可变集合是
 * final 类，NON_FINAL 类型策略不会为它们写类型信息，反序列化会失败。</p>
 *
 * <p>这里显式开启 default typing（NON_FINAL），并为 PageImpl 注册
 * 「内容 / 页码 / 页大小 / 总数」的专用序列化器，保证分页缓存可逆。</p>
 */
public final class CacheSerialization {

    private CacheSerialization() {
    }

    public static ObjectMapper cacheObjectMapper() {
        ObjectMapper mapper = JsonMapper.builder()
                .addModule(new JavaTimeModule())
                .build();
        mapper.registerModule(pageModule());
        // 用 Jackson 默认的 WRAPPER_ARRAY 类型信息：POJO 与集合（含不可变 List）都能往返，
        // 自定义 PageImpl 序列化器再显式实现 serializeWithType 配合它。
        mapper.activateDefaultTyping(
                LaissezFaireSubTypeValidator.instance,
                ObjectMapper.DefaultTyping.NON_FINAL);
        return mapper;
    }

    /** PageImpl 的扁平化编解码：content / pageNumber / pageSize / totalElements。 */
    public static SimpleModule pageModule() {
        SimpleModule module = new SimpleModule("scms-page-cache");
        module.addSerializer(PageImpl.class, new PageImplSerializer());
        module.addDeserializer(PageImpl.class, new PageImplDeserializer());
        return module;
    }

    /** 给基础 TTL 加 ±ratio 的随机抖动，避免同批缓存同时过期（雪崩）。 */
    public static Duration jitter(Duration base, double ratio) {
        long millis = base.toMillis();
        double factor = 1.0 + (Math.random() * 2 - 1) * ratio;
        return Duration.ofMillis(Math.max(1000L, (long) (millis * factor)));
    }

    @SuppressWarnings("rawtypes")
    static final class PageImplSerializer extends StdSerializer<PageImpl> {

        PageImplSerializer() {
            super(PageImpl.class);
        }

        @Override
        public void serialize(PageImpl value, JsonGenerator gen, SerializerProvider provider) throws IOException {
            gen.writeStartObject();
            writeFields(value, gen);
            gen.writeEndObject();
        }

        @Override
        public void serializeWithType(PageImpl value, JsonGenerator gen, SerializerProvider provider,
                                      com.fasterxml.jackson.databind.jsontype.TypeSerializer typeSer) throws IOException {
            WritableTypeId typeId = typeSer.writeTypePrefix(gen, typeSer.typeId(value, JsonToken.START_OBJECT));
            writeFields(value, gen);
            typeSer.writeTypeSuffix(gen, typeId);
        }

        private void writeFields(PageImpl value, JsonGenerator gen) throws IOException {
            gen.writeObjectField("content", value.getContent());
            gen.writeNumberField("pageNumber", value.getNumber());
            gen.writeNumberField("pageSize", value.getSize());
            gen.writeNumberField("totalElements", value.getTotalElements());
        }
    }

    @SuppressWarnings("rawtypes")
    static final class PageImplDeserializer extends StdDeserializer<PageImpl> {

        PageImplDeserializer() {
            super(PageImpl.class);
        }

        @Override
        public PageImpl deserialize(JsonParser parser, DeserializationContext context) throws IOException {
            JsonNode node = parser.getCodec().readTree(parser);
            JsonNode contentNode = node.get("content");
            List<Object> content = contentNode == null || contentNode.isNull()
                    ? List.of()
                    : parser.getCodec().readValue(contentNode.traverse(parser.getCodec()),
                    new TypeReference<List<Object>>() {
                    });
            int pageNumber = node.path("pageNumber").asInt(0);
            int pageSize = node.path("pageSize").asInt(Math.max(1, content.size()));
            long total = node.path("totalElements").asLong(content.size());
            return new PageImpl<>(content, PageRequest.of(pageNumber, pageSize), total);
        }
    }
}
