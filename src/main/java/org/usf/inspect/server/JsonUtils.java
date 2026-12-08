package org.usf.inspect.server;

import static java.util.Objects.nonNull;
import static org.usf.inspect.InspectCoreModule.jsonMapperBuilder;

import org.usf.inspect.Retention;
import org.usf.inspect.server.dto.BrowserConfigDto;
import org.usf.inspect.server.model.InstanceEnvironmentUpdate;
import org.usf.inspect.server.model.TraceBatch;
import org.usf.inspect.server.model.wrapper.MainSessionWrapper;
import org.usf.inspect.server.model.wrapper.RestSessionWrapper;

import lombok.NoArgsConstructor;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.cfg.DateTimeFeature;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.jsontype.NamedType;
import tools.jackson.databind.module.SimpleModule;

@NoArgsConstructor(access = lombok.AccessLevel.PRIVATE)
public final class JsonUtils {
	
	public static final JsonMapper defaultMapper;
    
	public static <T> T fromJson(String json, Class<T> valueType) {
        return nonNull(json) ? defaultMapper.readValue(json, valueType) : null;
    }

    public static String toJson(Object object) {
        return nonNull(object) ? defaultMapper.writeValueAsString(object) : null;
    }
    
	static {
		var serverModule = new SimpleModule()
				//TODO: backward compatibility with old versions of inspect-server, remove in future versions
				.addDeserializer(Retention.class, new RetentionConfigDeserializer())
				.registerSubtypes(
						new NamedType(MainSessionWrapper.class, "main"), //TODO remove this, we don't serialize MainSessionWrapper anymore
						new NamedType(RestSessionWrapper.class, "rest"), //TODO remove this, we don't serialize MainSessionWrapper anymore
						new NamedType(TraceBatch.class, "inst-trc"), //TODO: unnecessary, we don't serialize TraceBatch 
						new NamedType(InstanceEnvironmentUpdate.class, "inst-updt"), //TODO: unnecessary, we don't serialize InstanceEnvironmentUpdate
						new NamedType(BrowserConfigDto.class, "400"));

		defaultMapper = jsonMapperBuilder() //use same builder as core
				.addModules(serverModule)
				.enable(MapperFeature.USE_BASE_TYPE_AS_DEFAULT_IMPL) //use base type as default implementation for abstract types (default: false)
				.enable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS) //Write dates as timestamps (default: false)
				.disable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES) // skip null for primitive types, e.g. int, long, boolean, etc. (default: true)
				.build(); 
	}
}
