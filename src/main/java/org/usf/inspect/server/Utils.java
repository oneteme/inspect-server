package org.usf.inspect.server;

import static java.lang.Thread.ofVirtual;
import static java.util.Objects.isNull;
import static java.util.Objects.nonNull;
import static java.util.Optional.ofNullable;
import static java.util.concurrent.Executors.newFixedThreadPool;
import static java.util.stream.Collectors.joining;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.concurrent.ExecutorService;
import java.util.regex.Pattern;
import java.util.stream.LongStream;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class Utils {

    public static <T> T requireSingle(Collection<T> c){
    	if(isEmpty(c)) {
    		return null;
    	}
    	if(c.size() > 1) {
    		throw new IllegalArgumentException("too many results"); //custom exception
    	}
    	return c.iterator().next();
    }

    public static String joinValuesOrNull(String... args) {
        return nonNull(args) ? String.join(", ", args) : null;
    }

    public static boolean isEmpty(Collection<?> c) {
    	return isNull(c) || c.isEmpty();
    }

	public static Instant fromNullableTimestamp(Timestamp timestamp) {
		return ofNullable(timestamp).map(Timestamp::toInstant).orElse(null);
	}

	public static Timestamp fromNullableInstant(Instant instant) {
		return nonNull(instant) ? Timestamp.from(instant) : null;
	}

	public static String valueOfNullable(Object o) {// do not use Objects::toString
		return nonNull(o) ? o.toString() : null;
	}

	public static String  valueOfNullableArray(long[]array){
		return nonNull(array)
				? LongStream.of(array).mapToObj(Long::toString).collect(joining(","))
				: null;
	}

	public static ExecutorService virtualThreadExecutor(String name, int size) {
		return newFixedThreadPool(size, ofVirtual().name(name + "-", 0).factory());
	}

	private static final Pattern BOT_USER_AGENT = Pattern.compile("bot|spider|crawler|externalhit|slurp", Pattern.CASE_INSENSITIVE);

	//FIXME(@YoussefDahi) declare regex pattern as static final and reuse it
	public static String userAgentExtract(String userAgent) {
		if (userAgent == null) return null;
		try {
			// pour voir bots -> ils utilisent souvent "Chrome", là ils sont conservés bruts (pas normalisés en navigateur)
			if (BOT_USER_AGENT.matcher(userAgent).find()) {
				return userAgent;
			}
			if (userAgent.contains("Mozilla")) {

				var os = java.util.regex.Pattern.compile("Mozilla/([\\d.]+) (\\([^)]+\\))").matcher(userAgent);
				var osGroup = os.find() ? " " + os.group(2): "";

				// L'ordre est important (Edge contient Chrome, Chrome contient Safari)
				if (userAgent.contains("Edg") || userAgent.contains("Edge")) {
					var m = java.util.regex.Pattern.compile("(Edg|Edge)/([\\d.]+)").matcher(userAgent);
					return m.find() ? "Edge/" + m.group(2) + osGroup : "Edge" + osGroup;
				}

				if (userAgent.contains("Chrome")) {
					var m = java.util.regex.Pattern.compile("Chrome/([\\d.]+)").matcher(userAgent);
					return m.find() ? "Chrome/" + m.group(1) + osGroup : "Chrome" + osGroup;
				}

				if (userAgent.contains("Firefox")) {
					var m = java.util.regex.Pattern.compile("Firefox/([\\d.]+)").matcher(userAgent);
					return m.find() ? "Firefox/" + m.group(1) + osGroup : "Firefox" + osGroup;
				}

				if (userAgent.contains("Safari")) {
					var m = java.util.regex.Pattern.compile("Safari/([\\d.]+)").matcher(userAgent);
					return m.find() ? "Safari/" + m.group(1) + osGroup : "Safari" + osGroup;
				}
			}
			if (userAgent.contains("Postman")) {
				var m = java.util.regex.Pattern.compile("PostmanRuntime/([\\d.]+)").matcher(userAgent);
				return m.find() ? "Postman/" + m.group(1) : "Postman";
			}
			return userAgent;
		} catch (Exception e) {
			log.error("Utils.userAgentExtract: error while extracting user agent from '{}'", userAgent, e);
			return userAgent;
		}
	}

	public static String contentTypeExtract(String contentType) {
		if (nonNull(contentType)) {
			try {
				var cnt = contentType.split("/");
				var val = cnt.length == 2 ? cnt[1] : contentType;
				if(val.contains("json") || val.contains("problem+json")) return "JSON";
				if(val.contains("xml")) return "XML";
				if(val.contains("octet-stream")) return "STREAM";
				if(val.contains("vnd.openxmlformats-officedocument.spreadsheetml.sheet")) return "XLSX";
				if(val.contains("vnd.ms-excel")) return "XLS";
				if(val.contains("zip")) return "ZIP";
				if(val.contains("gzip")) return "GZIP";
				if(val.contains("x-www-form-urlencoded")) return "FORM";
				if(val.contains("vnd.openxmlformats-officedocument.wordprocessingml.document")) return "DOCX";
				if(val.contains("msword")) return "DOC";
				if(val.contains("pdf")) return "PDF";
				if(val.contains("html")) return "HTML";
				if(val.contains("plain")) return "TXT";
				if(val.contains("javascript")) return "JS";
				if(val.contains("css")) return "CSS";
				if(val.contains("csv")) return "CSV";
				if(val.contains("jpeg")) return "JPEG";
				if(val.contains("png")) return "PNG";
				return val;
			} catch (Exception e) { 
				log.error("Utils.contentTypeExtract: error while extracting content type from '{}'", contentType, e);
			}
		}
		return contentType;
	}
}
