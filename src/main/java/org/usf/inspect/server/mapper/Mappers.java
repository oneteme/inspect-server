package org.usf.inspect.server.mapper;

import static java.util.Optional.ofNullable;
import static org.usf.inspect.server.JsonUtils.defaultMapper;
import static org.usf.inspect.server.JsonUtils.fromJson;
import static org.usf.inspect.server.Utils.fromNullableTimestamp;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.usf.inspect.*;
import org.usf.inspect.server.dto.DatabaseRequestDto;
import org.usf.inspect.server.dto.DirectoryRequestDto;
import org.usf.inspect.server.dto.FtpRequestDto;
import org.usf.inspect.server.dto.MailRequestDto;
import org.usf.inspect.server.dto.MainSessionDto;
import org.usf.inspect.server.dto.RestRequestDto;
import org.usf.inspect.server.dto.RestSessionDto;
import org.usf.inspect.server.dto.SessionEventDto;
import org.usf.inspect.server.model.DatabaseRequest;
import org.usf.inspect.server.model.DirectoryRequest;
import org.usf.inspect.server.model.FtpRequest;
import org.usf.inspect.server.model.LocalRequest;
import org.usf.inspect.server.model.MailRequest;
import org.usf.inspect.server.model.MainSession;
import org.usf.inspect.server.model.RestRequest;
import org.usf.inspect.server.model.RestSession;
import org.usf.inspect.server.model.TraceBatch;
import org.usf.jquery.core.ResultSetMapper;
import org.usf.jquery.core.RowMapper;

import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;

public class Mappers {
    private static final String COLUMN_APP_NAME = "appName";
    private static final String COLUMN_COMMAND = "command";
    private static final String COLUMN_ERROR_MESSAGE = "errMsg";
    private static final String COLUMN_ERROR_TYPE = "errType";
    private static final String COLUMN_INSTANCE_ENV = "instanceEnv";
    private static final String COLUMN_LOCATION = "location";
    private static final String COLUMN_METHOD = "method";
    private static final String COLUMN_ORDER = "order";
    private static final String COLUMN_PARENT = "parent";
    private static final String COLUMN_PAYLOAD = "payload";
    private static final String COLUMN_PROTOCOL = "protocol";
    private static final String COLUMN_STACKTRACE = "stacktrace";
    private static final String COLUMN_START = "start";
    private static final String COLUMN_STATUS = "status";
    private static final String COLUMN_THREAD = "thread";

    public static ResultSetMapper<InstanceEnvironment> instanceEnvironmentResultSetMapper() {
        return rs -> {
            if (rs.next()) {
                var instanceEnvironment = new InstanceEnvironment(
                        rs.getObject("id", UUID.class),
                        fromNullableTimestamp(rs.getTimestamp(COLUMN_START)),
                        InstanceType.valueOf(rs.getString("type")),
                        rs.getString(COLUMN_APP_NAME),
                        rs.getString("version"),
                        rs.getString("environement"),
                        rs.getString("address"),
                        rs.getString("os"),
                        rs.getString("re"),
                        rs.getString("user"),
                        rs.getString("branch"),
                        rs.getString("hash"),
                        rs.getString("collector"),
                        rs.getString("additionalProperties") != null
                                ? defaultMapper.readValue(
                                rs.getString("additionalProperties"),
                                new TypeReference<Map<String, String>>() {})
                                : null,
                        fromJson(rs.getString("configuration"), InspectCollectorProperties.class)
                        //rs.getString(ADDITIONAL_PROPERTIES.reference()) != null ? mapper.readValue(rs.getString(ADDITIONAL_PROPERTIES.reference()), new TypeReference<Map<String, String>>() {}) : null,
                        //rs.getString(CONFIGURATION.reference()) != null ? mapper.readValue(rs.getString(CONFIGURATION.reference()), InspectCollectorConfiguration.class) : null
                );
                instanceEnvironment.setResource(fromJson(rs.getString("resource"), MachineResource.class));
                instanceEnvironment.setEnd(fromNullableTimestamp(rs.getTimestamp("end")));
                instanceEnvironment.setNamespace(rs.getString("namespace"));
                return instanceEnvironment;
            }
            return null;
        };
    }

    public static RowMapper<ReportEvent> logEntryRowMapper() {
        return (rs, row) -> {
                return new ReportEvent(
                        fromNullableTimestamp(rs.getTimestamp(COLUMN_START)),
                        null,
                        null,
                        rs.getString("logMessage"),
                        null,
                        rs.getString(COLUMN_STACKTRACE) != null ? defaultMapper.readValue(rs.getString(COLUMN_STACKTRACE), new TypeReference<StackTraceRow[]>() {
                        }) : null
                );
        };
    }

    public static RowMapper<TraceBatch> instanceTraceRowMapper() {
        return (rs, row) ->
                new TraceBatch(
                		fromNullableTimestamp(rs.getTimestamp(COLUMN_START)),
                		rs.getInt("attempts"),
//                        rs.getString("filename"),
                        rs.getObject(COLUMN_INSTANCE_ENV, UUID.class),
                        rs.getInt("traceCount"),
                        rs.getInt("pending"),
                        0
                );
    }

    public static RowMapper<SystemMetrics> machineResourceUsageRowMapper() {
        return (rs, row) ->
                new SystemMetrics(
                        fromNullableTimestamp(rs.getTimestamp(COLUMN_START)),
                        rs.getInt("usedHeap"),
                        rs.getInt("commitedHeap"),
                        rs.getInt("usedDiskSpace"),
                        0, // activeThreadCount
                        0, // startedThreadCount
                        (byte)0  // cpuUsage
                );
    }

    public static RestSessionDto defaultRestSession(ResultSet rs) throws SQLException {
        var restSession = new RestSessionDto();
        restSession.setId(rs.getObject("id", UUID.class));
        restSession.setMethod(rs.getString(COLUMN_METHOD));
        restSession.setProtocol(rs.getString(COLUMN_PROTOCOL));
        restSession.setPath(rs.getString("path"));
        restSession.setQuery(rs.getString("query"));
        restSession.setStatus(rs.getShort(COLUMN_STATUS));
        restSession.setStart(fromNullableTimestamp(rs.getTimestamp(COLUMN_START)));
        restSession.setEnd(fromNullableTimestamp(rs.getTimestamp("end")));
        restSession.setName(rs.getString("apiName"));
        restSession.setUser(rs.getString("user"));
        return restSession;
    }

    public static RowMapper<RestSessionDto> restSessionRowMapper() {
        return (rs, row) -> {
            RestSessionDto out = defaultRestSession(rs);
            out.setAppName(rs.getString(COLUMN_APP_NAME));
            return out;
        };
    }

    public static ResultSetMapper<RestSession> restSessionResultSetMapper() {
        return rs->{
            if (rs.next()) {
                RestSession out = defaultRestSession(rs);
                out.setHost(rs.getString("host"));
                out.setPort(rs.getInt("port"));
                out.setContentType(rs.getString("media"));
                out.setAuthScheme(rs.getString("auth"));
                out.setInDataSize(rs.getLong("sizeIn"));
                out.setOutDataSize(rs.getLong("sizeOut"));
                out.setInContentEncoding(rs.getString("contentEncodingIn"));
                out.setOutContentEncoding(rs.getString("contentEncodingOut"));
                out.setThreadName(rs.getString(COLUMN_THREAD));
                out.setUserAgent(rs.getString("userAgt"));
                out.setRequestsMask(rs.getInt("mask"));
                out.setInstanceId(rs.getObject(COLUMN_INSTANCE_ENV, UUID.class));
                out.setCacheControl(rs.getString("cacheControl"));
                out.setLinked(rs.getBoolean("linked"));
                out.setAsyncDuration(rs.getObject("asyncDuration", Long.class));
                try {
                    String intermediateNodesStr = rs.getString("intermediateNodes");
                    if (intermediateNodesStr != null) {
                        out.setIntermediateNodes(Arrays.asList(intermediateNodesStr.split(",")));
                    }
                } catch (JacksonException e) {
                    throw new RuntimeException(e);
                }
                return out;
            }
            return null;
        };
    }

    public static RowMapper<HttpSessionStage> restSessionStageRowMapper(){
        return (rs, row) -> {
            HttpSessionStage out = new HttpSessionStage(
                    rs.getObject(COLUMN_PARENT, UUID.class), // ou "requestId" selon alias SQL
                    rs.getInt(COLUMN_ORDER)
            );
            out.setName(rs.getString("name"));
            out.setStart(fromNullableTimestamp(rs.getTimestamp(COLUMN_START)));
            out.setEnd(fromNullableTimestamp(rs.getTimestamp("end")));
            return out;
        };
    }

    public static RowMapper<RestSession> restSessionPulseRowMapper() {
        return (rs, row) -> {
            RestSession out = new RestSession();
            out.setId(rs.getObject("id", UUID.class));
            out.setMethod(rs.getString(COLUMN_METHOD));
            out.setPath(rs.getString("path"));
            out.setStatus(rs.getShort(COLUMN_STATUS));
            out.setStart(fromNullableTimestamp(rs.getTimestamp(COLUMN_START)));
            out.setEnd(fromNullableTimestamp(rs.getTimestamp("end")));
            out.setName(rs.getString("apiName"));
            out.setUser(rs.getString("user"));
            out.setHost(rs.getString("host"));
            out.setThreadName(rs.getString(COLUMN_THREAD));
            return out;
        };
    }

    public static MainSessionDto defaultMainSession(ResultSet rs) throws SQLException {
        var mainSession = new MainSessionDto();
        mainSession.setId(rs.getObject("id", UUID.class));
        mainSession.setType(rs.getString("type"));
        mainSession.setStart(fromNullableTimestamp(rs.getTimestamp(COLUMN_START)));
        mainSession.setEnd(fromNullableTimestamp(rs.getTimestamp("end")));
        mainSession.setName(rs.getString("name"));
        mainSession.setUser(rs.getString("user"));
        mainSession.setLocation(rs.getString(COLUMN_LOCATION));
        mainSession.setStatus(rs.getShort(COLUMN_STATUS));
        return mainSession;
    }

    public static RowMapper<MainSessionDto> mainSessionRowMapper(){
        return (rs, row) -> {
            MainSessionDto out = defaultMainSession(rs);
            out.setAddress(rs.getString("address"));
            out.setAppName(rs.getString(COLUMN_APP_NAME));
            return out;
        };
    }

    public static ResultSetMapper<MainSession> mainSessionResultSetMapper() {
        return rs -> {
            if (rs.next()) {
                MainSession out = defaultMainSession(rs);
                out.setType(rs.getString("type"));
                out.setAsyncDuration(rs.getObject("asyncDuration", Long.class));
                out.setThreadName(rs.getString(COLUMN_THREAD));
                out.setInstanceId(rs.getObject(COLUMN_INSTANCE_ENV, UUID.class));
                out.setRequestsMask(rs.getInt("mask"));
                return out;
            }
            return null;
        };
    }

    public static RowMapper<MainSession> mainSessionPulseRowMapper(){
        return (rs, row) -> {
            MainSession out = new MainSession();
            out.setId(rs.getObject("id", UUID.class)); // add value of nullable
            out.setName(rs.getString("name"));
            out.setStart(fromNullableTimestamp(rs.getTimestamp(COLUMN_START)));
            out.setEnd(fromNullableTimestamp(rs.getTimestamp("end")));
            out.setType(rs.getString("type"));
            out.setLocation(rs.getString(COLUMN_LOCATION));
            out.setThreadName(rs.getString(COLUMN_THREAD));
            return out;
        };
    }

    public static RestRequestDto defaultRestRequest(ResultSet rs) throws SQLException {
        RestRequestDto out = new RestRequestDto();
        out.setId(rs.getObject("id", UUID.class));
        out.setSessionId(rs.getObject(COLUMN_PARENT, UUID.class));
        out.setProtocol(rs.getString(COLUMN_PROTOCOL));
        out.setHost(rs.getString("host"));
        out.setPath(rs.getString("path"));
        out.setQuery(rs.getString("query"));
        out.setMethod(rs.getString(COLUMN_METHOD));
        out.setStatus(rs.getShort(COLUMN_STATUS));
        out.setStart(fromNullableTimestamp(rs.getTimestamp(COLUMN_START)));
        out.setEnd(fromNullableTimestamp(rs.getTimestamp("end")));
        out.setThreadName(rs.getString(COLUMN_THREAD));
        out.setUser(rs.getString("user"));
        out.setBodyContent(rs.getString("bodyContent"));
        out.setLinked(rs.getBoolean("linked"));
        return out;
    }

    public static ResultSetMapper<RestRequest> restRequestResultSetMapper() {
        return rs -> {
            if (rs.next()) {
                var out = defaultRestRequest(rs);
                out.setPort(rs.getInt("port"));
                out.setInDataSize(rs.getLong("sizeIn"));
                out.setOutDataSize(rs.getLong("sizeOut"));
                out.setInContentEncoding(rs.getString("contentEncodingIn"));
                out.setOutContentEncoding(rs.getString("contentEncodingOut"));
                out.setAuthScheme(rs.getString("auth"));
                out.setInstanceId(rs.getObject(COLUMN_INSTANCE_ENV, UUID.class));
                return out;
            }
            return null;
        };
    }

    public static RowMapper<RestRequestDto> restRequestRowMapper() {
        return (rs, row) -> defaultRestRequest(rs);
    }

    public static RowMapper<HttpRequestStage> restRequestStageRowMapper() {
        return (rs, row) -> {
            HttpRequestStage out = new HttpRequestStage(
                    rs.getObject(COLUMN_PARENT, UUID.class), // adapte au vrai alias SQL
                    rs.getInt(COLUMN_ORDER)
            );
            out.setName(rs.getString("name"));
            out.setStart(fromNullableTimestamp(rs.getTimestamp(COLUMN_START)));
            out.setEnd(fromNullableTimestamp(rs.getTimestamp("end")));
            out.setException(getExceptionInfoIfNotNull(
                    rs.getString(COLUMN_ERROR_TYPE),
                    rs.getString(COLUMN_ERROR_MESSAGE),
                    rs.getString(COLUMN_STACKTRACE) != null
                            ? defaultMapper.readValue(rs.getString(COLUMN_STACKTRACE), new TypeReference<StackTraceRow[]>() {})
                            : null
            ));
            return out;
        };
    }

    public static RowMapper<LocalRequest> localRequestRowMapper(){
        return (rs, row) -> {
            LocalRequest out = new LocalRequest();
            out.setId(rs.getObject("id", UUID.class));
            out.setName(rs.getString("name"));
            out.setLocation(rs.getString(COLUMN_LOCATION));
            out.setStart(fromNullableTimestamp(rs.getTimestamp(COLUMN_START)));
            out.setEnd(fromNullableTimestamp(rs.getTimestamp("end")));
            out.setUser(rs.getString("user"));
            out.setThreadName(rs.getString(COLUMN_THREAD));
            out.setType(rs.getString("type"));
            out.setStatus(rs.getShort(COLUMN_STATUS));
            return out;
        };
    }

    private static DatabaseRequestDto defaultDatabaseRequest(ResultSet rs) throws SQLException {
        DatabaseRequestDto out = new DatabaseRequestDto();
        out.setId(rs.getObject("id", UUID.class));
        out.setSessionId(rs.getObject(COLUMN_PARENT, UUID.class));
        out.setHost(rs.getString("host"));
        out.setName(rs.getString("db"));
        out.setStart(fromNullableTimestamp(rs.getTimestamp(COLUMN_START)));
        out.setEnd(fromNullableTimestamp(rs.getTimestamp("end")));
        out.setUser(rs.getString("user"));
        out.setThreadName(rs.getString(COLUMN_THREAD));
        out.setCommand(rs.getString(COLUMN_COMMAND));
        out.setSchema(rs.getString("schema"));
        out.setProductName(rs.getString("dbName"));
        out.setStatus(rs.getShort(COLUMN_STATUS));
        return out;
    }

    public static RowMapper<DatabaseRequestDto> databaseRequestRowMapper() {
        return  (rs, row) -> defaultDatabaseRequest(rs);
    }

    public static ResultSetMapper<DatabaseRequest> databaseRequestResultSetMapper() { // return null
        return rs -> {
            if (rs.next()) {
                DatabaseRequest out = defaultDatabaseRequest(rs);
                out.setDriverVersion(rs.getString("driver"));
                out.setProductVersion(rs.getString("dbVersion"));
                out.setPort(rs.getInt("port"));
                out.setInstanceId(rs.getObject(COLUMN_INSTANCE_ENV, UUID.class));
                return out;
            }
            return null;
        };
    }

    public static RowMapper<DatabaseRequestStage> databaseRequestStageRowMapper(){
        return (rs, row) -> {
            DatabaseRequestStage out = new DatabaseRequestStage(
                    rs.getObject(COLUMN_PARENT, UUID.class), // adapte au vrai alias SQL
                    rs.getInt(COLUMN_ORDER)
            );
            out.setName(rs.getString("name"));
            out.setStart(fromNullableTimestamp(rs.getTimestamp(COLUMN_START)));
            out.setEnd(fromNullableTimestamp(rs.getTimestamp("end")));
            out.setCommand(rs.getString(COLUMN_COMMAND));
            out.setPayload(fromJson(rs.getString(COLUMN_PAYLOAD), StagePayload.class));
                out.setException(getExceptionInfoIfNotNull(
                        rs.getString(COLUMN_ERROR_TYPE),
                        rs.getString(COLUMN_ERROR_MESSAGE),
                        rs.getString(COLUMN_STACKTRACE) != null
                                ? defaultMapper.readValue(rs.getString(COLUMN_STACKTRACE), new TypeReference<StackTraceRow[]>() {})
                                : null
                ));
            return out;
        };
    }

    private static FtpRequestDto defaultFtpRequest(ResultSet rs) throws SQLException {
        FtpRequestDto out = new FtpRequestDto();
        out.setId(rs.getObject("id", UUID.class));
        out.setSessionId(rs.getObject(COLUMN_PARENT, UUID.class));
        out.setHost(rs.getString("host"));
        out.setStart(fromNullableTimestamp(rs.getTimestamp(COLUMN_START)));
        out.setEnd(fromNullableTimestamp(rs.getTimestamp("end")));
        out.setThreadName(rs.getString(COLUMN_THREAD));
        out.setUser(rs.getString("user"));
        out.setStatus(rs.getShort(COLUMN_STATUS));
        out.setCommand(rs.getString(COLUMN_COMMAND));
        return out;
    }

    public static RowMapper<FtpRequestDto> ftpRequestRowMapper(){
        return (rs, row) -> defaultFtpRequest(rs);
    }

    public static ResultSetMapper<FtpRequest> ftpRequestResultSetMapper() {
        return rs -> {
            if (rs.next()) {
                FtpRequest out = defaultFtpRequest(rs);
                out.setPort(rs.getInt("port"));
                out.setProtocol(rs.getString(COLUMN_PROTOCOL));
                out.setServerVersion(rs.getString("serverVersion"));
                out.setClientVersion(rs.getString("clientVersion"));
                out.setInstanceId(rs.getObject(COLUMN_INSTANCE_ENV, UUID.class));
                return out;
            }
            return null;
        };
    }

    public static RowMapper<FtpRequestStage> ftpRequestStageRowMapper(){
        return (rs, row) -> {
            FtpRequestStage out = new FtpRequestStage(
                    rs.getObject(COLUMN_PARENT, UUID.class), // adapte au vrai alias SQL
                    rs.getInt(COLUMN_ORDER)
            );
            out.setName(rs.getString("name"));
            out.setStart(fromNullableTimestamp(rs.getTimestamp(COLUMN_START)));
            out.setEnd(fromNullableTimestamp(rs.getTimestamp("end")));
            out.setCommand(rs.getString(COLUMN_COMMAND));
            out.setPayload(fromJson(rs.getString(COLUMN_PAYLOAD), StagePayload.class));
                out.setException(getExceptionInfoIfNotNull(
                        rs.getString(COLUMN_ERROR_TYPE),
                        rs.getString(COLUMN_ERROR_MESSAGE),
                        rs.getString(COLUMN_STACKTRACE) != null
                                ? defaultMapper.readValue(rs.getString(COLUMN_STACKTRACE), new TypeReference<StackTraceRow[]>() {})
                                : null
                ));
            return out;
        };
    }

    private static MailRequestDto defaultSmtpRequest(ResultSet rs) throws SQLException{
        MailRequestDto out = new MailRequestDto();
        out.setId(rs.getObject("id", UUID.class));
        out.setSessionId(rs.getObject(COLUMN_PARENT, UUID.class));
        out.setHost(rs.getString("host"));
        out.setStart(fromNullableTimestamp(rs.getTimestamp(COLUMN_START)));
        out.setEnd(fromNullableTimestamp(rs.getTimestamp("end")));
        out.setThreadName(rs.getString(COLUMN_THREAD));
        out.setUser(rs.getString("user"));
        out.setStatus(rs.getShort(COLUMN_STATUS));
        out.setCommand(rs.getString(COLUMN_COMMAND));
        return out;
    }

    public static RowMapper<MailRequestDto> smtpRequestRowMapper(){
        return (rs, row) -> defaultSmtpRequest(rs);
    }

    public static ResultSetMapper<MailRequest> smtpRequestResultSetMapper() {
        return rs -> {
            if (rs.next()) {
                MailRequest out = defaultSmtpRequest(rs);
                out.setPort(rs.getInt("port"));
                out.setInstanceId(rs.getObject(COLUMN_INSTANCE_ENV, UUID.class));
                return out;
            }
            return null;
        };
    }

    public static RowMapper<MailRequestStage> smtpRequestStageRowMapper(){
        return (rs, row) -> {
            MailRequestStage out = new MailRequestStage(
                    rs.getObject(COLUMN_PARENT, UUID.class),
                    rs.getInt(COLUMN_ORDER)
            );
            out.setName(rs.getString("name"));
            out.setCommand(rs.getString(COLUMN_COMMAND));
            out.setStart(fromNullableTimestamp(rs.getTimestamp(COLUMN_START)));
            out.setEnd(fromNullableTimestamp(rs.getTimestamp("end")));
                out.setException(getExceptionInfoIfNotNull(
                        rs.getString(COLUMN_ERROR_TYPE),
                        rs.getString(COLUMN_ERROR_MESSAGE),
                        rs.getString(COLUMN_STACKTRACE) != null
                                ? defaultMapper.readValue(rs.getString(COLUMN_STACKTRACE), new TypeReference<StackTraceRow[]>() {})
                                : null
                ));
            return out;
        };
    }

    public static RowMapper<Mail> smtpRequestMailRowMapper(){
        return (rs, row) -> {
            var out = new Mail();
            out.setContentType(rs.getString("media"));
            out.setFrom(ofNullable(rs.getString("from")).map(str -> Arrays.stream(str.split(",")).toArray(String[]::new)).orElse(null));
            out.setRecipients(ofNullable(rs.getString("recipients")).map(str -> Arrays.stream(str.split(",")).toArray(String[]::new)).orElse(null));
            out.setReplyTo(ofNullable(rs.getString("replyTo")).map(str -> Arrays.stream(str.split(",")).toArray(String[]::new)).orElse(null));
            out.setSize(rs.getInt("size"));
            out.setSubject(rs.getString("subject"));
            return out;
        };
    }

    private static DirectoryRequestDto defaultLdapRequest(ResultSet rs) throws SQLException{
        DirectoryRequestDto out = new DirectoryRequestDto();
        out.setId(rs.getObject("id", UUID.class));
        out.setHost(rs.getString("host"));
        out.setStart(fromNullableTimestamp(rs.getTimestamp(COLUMN_START)));
        out.setEnd(fromNullableTimestamp(rs.getTimestamp("end")));
        out.setThreadName(rs.getString(COLUMN_THREAD));
        out.setUser(rs.getString("user"));
        out.setStatus(rs.getShort(COLUMN_STATUS));
        out.setCommand(rs.getString(COLUMN_COMMAND));
        return out;
    }

    public static RowMapper<DirectoryRequestDto> ldapRequestRowMapper(){
        return (rs, row) -> defaultLdapRequest(rs);
    }

    public static ResultSetMapper<DirectoryRequest> ldapRequestResultSetMapper() {
        return rs -> {
            if (rs.next()) {
                DirectoryRequest out = defaultLdapRequest(rs);
                out.setSessionId(rs.getObject(COLUMN_PARENT, UUID.class));
                out.setPort(rs.getInt("port"));
                out.setProtocol(rs.getString(COLUMN_PROTOCOL));
                out.setInstanceId(rs.getObject(COLUMN_INSTANCE_ENV, UUID.class));
                return out;
            }
            return null;
        };

    }

    public static RowMapper<DirectoryRequestStage> ldapRequestStageRowMapper(){
        return (rs, row) -> {
            var out = new DirectoryRequestStage(
                    rs.getObject(COLUMN_PARENT, UUID.class), // adapte au vrai alias SQL
                    rs.getInt(COLUMN_ORDER)
            );
            out.setName(rs.getString("name"));
            out.setCommand(rs.getString(COLUMN_COMMAND));
            out.setStart(fromNullableTimestamp(rs.getTimestamp(COLUMN_START)));
            out.setEnd(fromNullableTimestamp(rs.getTimestamp("end")));
            out.setPayload(fromJson(rs.getString(COLUMN_PAYLOAD), StagePayload.class));
            out.setException(getExceptionInfoIfNotNull(
                        rs.getString(COLUMN_ERROR_TYPE),
                        rs.getString(COLUMN_ERROR_MESSAGE),
                        rs.getString(COLUMN_STACKTRACE) != null
                                ? defaultMapper.readValue(rs.getString(COLUMN_STACKTRACE), new TypeReference<StackTraceRow[]>() {})
                                : null
                ));
            return out;
        };
    }

    public static ResultSetMapper<Map<Long, ExceptionTrace>> exceptionByRequestResultSetMapper() {
        return rs -> {
            Map<Long, ExceptionTrace> out = new HashMap<>();
            while(rs.next()) {
                out.put(rs.getLong(COLUMN_PARENT), new ExceptionTrace(rs.getString(COLUMN_ERROR_TYPE), rs.getString(COLUMN_ERROR_MESSAGE), null, null));
            }
            return out;
        };
    }

    public static RowMapper<ExceptionTrace> exceptionRowMapper() {
        return (rs, row) -> {
            var exception = new ExceptionTrace(
                    rs.getString(COLUMN_ERROR_TYPE),
                    rs.getString(COLUMN_ERROR_MESSAGE),
                    fromJson(rs.getString(COLUMN_STACKTRACE), StackTraceRow[].class),
                    null
            );
            exception.setTraceId(rs.getObject(COLUMN_PARENT, UUID.class));
            exception.setOffset(rs.getLong(COLUMN_ORDER));
            return exception;
        };
    }


    public static RowMapper<SessionEvent> sessionEventRowMapper(){
        return (rs, row) -> {
            return new SessionEvent(
                    fromNullableTimestamp(rs.getTimestamp(COLUMN_START)),
                    rs.getString("type"),
                    rs.getString("value"),
                    rs.getString("scope"), //TODO change it
                    rs.getString(COLUMN_LOCATION),
                    rs.getObject("sessionId", UUID.class)
            );
        };
    }

    public static RowMapper<SessionEventDto> sessionEventMapper(){
        return (rs, row) -> {
            var out = new SessionEventDto();
            out.setInstant(fromNullableTimestamp(rs.getTimestamp(COLUMN_START)));
            out.setType(rs.getString("type"));
            out.setValue(rs.getString("value"));
            out.setSessionId(rs.getObject("sessionId", UUID.class));
            out.setNamespace(rs.getString("namespace"));
            out.setAppName(rs.getString(COLUMN_APP_NAME));
            return out;
        };
    }

    public static ExceptionTrace getExceptionInfoIfNotNull(String className, String message, StackTraceRow[] stackTraceRows) {
        if (className != null || message != null) {
            return new ExceptionTrace(className, message, stackTraceRows, null);
        }
        return null;
    }
}
