package org.usf.inspect.server.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.usf.inspect.ExceptionTrace;
import org.usf.inspect.server.erm.*;
import org.usf.inspect.server.model.wrapper.RestRequestWrapper;
import org.usf.inspect.server.model.wrapper.RestSessionWrapper;
import org.usf.jquery.core.QueryComposer;
import org.usf.jquery.mvc.StoreManager;

import java.util.*;

import static org.usf.inspect.server.erm.ViewRegistryConstant.*;
import static org.usf.inspect.server.Utils.fromNullableTimestamp;
import static org.usf.inspect.server.Utils.requireSingle;
import static org.usf.jquery.core.Join.innerJoin;

@Slf4j
@Service
public class CompareService {

    public Map<String, Object> getComparedSession(UUID id) {
        var request = getRestRequestById(id);
        var exceptions = getExceptionTraceById(id);
        var result = new HashMap<String, Object>();
        if (request != null) {
            var name = getApiNameById(id);
            if (name != null) {
                request.setName(name);
            }
            var requestExceptions = exceptions.get(REQUEST);
            if (!requestExceptions.isEmpty()) {
                request.setException(requestExceptions.getFirst());
            }
            result.put(REQUEST, request);
        }
        var session = getRestSessionById(id);
        if (session != null) {
            session.setExceptions(exceptions.get(SESSION));
            result.put(SESSION, session);
        }

        if(result.isEmpty()) {
            throw new NoSuchElementException("neither session nor request found");
        }
        return result;
    }

    private String getApiNameById(UUID id) {
        var r = getApiNameRestSessionById(id);
        if (r != null) {
            return r;
        }
        return getApiNameMainSessionById(id);
    }

    private String getApiNameRestSessionById(UUID id) {
        InspectStore store = StoreManager.getInstance().getStore(InspectStore.class);
        RestSessionCatalog restSession = store.restSession();
        RestRequestCatalog restRequest = store.restRequest();
        var v = new QueryComposer()
                .columns(restSession.apiName())
                .joins(restSession.restRequest().getJoins())
                .criterias(restRequest.id().eq(id));
        return store.execute(v.compose(store), rs -> rs.next() ? rs.getString(COLUMN_API_NAME) : null);
    }

    private String getApiNameMainSessionById(UUID id) {
        InspectStore store = StoreManager.getInstance().getStore(InspectStore.class);
        MainSessionCatalog mainSession = store.mainSession();
        RestRequestCatalog restRequest = store.restRequest();
        var v = new QueryComposer()
                .columns(mainSession.name())
                .joins(mainSession.restRequest().getJoins())
                .criterias(restRequest.id().eq(id));
        return store.execute(v.compose(store), rs -> rs.next() ? rs.getString(COLUMN_NAME) : null);
    }

    private Map<String, List<ExceptionTrace>> getExceptionTraceById(UUID id){
        InspectStore store = StoreManager.getInstance().getStore(InspectStore.class);
        ExceptionCatalog exception = store.exception();
        var v = new QueryComposer()
                .columns(exception.errType(), exception.errMsg(), exception.traceType())
                .criterias(exception.parent().eq(id));
        return store.execute(v.compose(store), rs -> {
            var exceptions = new HashMap<String, List<ExceptionTrace>>();
            exceptions.put(SESSION, new ArrayList<>());
            exceptions.put(REQUEST, new ArrayList<>());
            while (rs.next()) {
                var exceptionTrace = new ExceptionTrace(rs.getString(COLUMN_ERROR_TYPE), rs.getString(COLUMN_ERROR_MESSAGE), null, null);
                int traceType = rs.getInt(COLUMN_TRACE_TYPE);
                if (traceType == 2) {
                    exceptions.get(SESSION).add(exceptionTrace);
                } else if (traceType == 10) {
                    exceptions.get(REQUEST).add(exceptionTrace);
                }
            }
            return exceptions;
        });
    }

    private RestSessionWrapper getRestSessionById(UUID id) {
        InspectStore store = StoreManager.getInstance().getStore(InspectStore.class);
        RestSessionCatalog restSession = store.restSession();
        InstanceCatalog instance = store.instance();
        var v = new QueryComposer()
                .columns(restSession.id(), restSession.apiName(), restSession.method(),
                        restSession.protocol(), restSession.host(), restSession.port(), restSession.path(), restSession.query(),
                        restSession.media(), restSession.auth(), restSession.status(), restSession.sizeIn(), restSession.sizeOut(),
                        restSession.contentEncodingIn(), restSession.contentEncodingOut(), restSession.start(), restSession.end(), restSession.thread(),
                        restSession.mask(), restSession.user(), restSession.cacheControl(), restSession.userAgt(), restSession.instanceEnv(),
                        instance.appName(), instance.os(), instance.re(), instance.address(), instance.branch(), instance.hash(), instance.environement(), instance.version())
                .joins(innerJoin(instance.getView(), restSession.instanceEnv().eq(instance.id()).and(restSession.start().ge(instance.start()))))
                .criterias(restSession.id().eq(id));
        return requireSingle(store.execute(v.compose(store), rs -> {
            var sessions = new ArrayList<RestSessionWrapper>();
            while (rs.next()) {
                var session = new RestSessionWrapper();
                session.setId(rs.getObject(COLUMN_ID, UUID.class));
                session.setMethod(rs.getString(COLUMN_METHOD));
                session.setProtocol(rs.getString(COLUMN_PROTOCOL));
                session.setHost(rs.getString(COLUMN_HOST));
                session.setPort(rs.getInt(COLUMN_PORT));
                session.setPath(rs.getString(COLUMN_PATH));
                session.setQuery(rs.getString(COLUMN_QUERY));
                session.setContentType(rs.getString(COLUMN_MEDIA));
                session.setAuthScheme(rs.getString(COLUMN_AUTH));
                session.setStatus(rs.getShort(COLUMN_STATUS));
                session.setInDataSize(rs.getLong(COLUMN_SIZE_IN));
                session.setOutDataSize(rs.getLong(COLUMN_SIZE_OUT));
                session.setInContentEncoding(rs.getString(COLUMN_CONTENT_ENCODING_IN));
                session.setOutContentEncoding(rs.getString(COLUMN_CONTENT_ENCODING_OUT));
                session.setStart(fromNullableTimestamp(rs.getTimestamp(COLUMN_START)));
                session.setEnd(fromNullableTimestamp(rs.getTimestamp(COLUMN_END)));
                session.setThreadName(rs.getString(COLUMN_THREAD));
                session.setName(rs.getString(COLUMN_API_NAME));
                session.setUserAgent(rs.getString(COLUMN_USER_AGENT));
                session.setUser(rs.getString(COLUMN_USER));
                session.setInstanceId(rs.getObject(COLUMN_INSTANCE_ENV, UUID.class));
                session.setCacheControl(rs.getString(COLUMN_CACHE_CONTROL));
                session.setOs(rs.getString(COLUMN_OS));
                session.setRe(rs.getString(COLUMN_RE));
                session.setAddress(rs.getString(COLUMN_ADDRESS));
                session.setAppName(rs.getString(COLUMN_APP_NAME));
                session.setRequestsMask(rs.getInt(COLUMN_MASK));
                session.setBranch(rs.getString(COLUMN_BRANCH));
                session.setHash(rs.getString(COLUMN_HASH));
                session.setEnvironment(rs.getString(COLUMN_ENVIRONEMENT));
                session.setVersion(rs.getString(COLUMN_VERSION));
                sessions.add(session);
            }
            return sessions;
        }));
    }

    private RestRequestWrapper getRestRequestById(UUID id) {
        InspectStore store = StoreManager.getInstance().getStore(InspectStore.class);
        RestRequestCatalog restRequest = store.restRequest();
        InstanceCatalog instance = store.instance();
        var v = new QueryComposer()
                .columns(restRequest.id(), restRequest.protocol(), restRequest.auth(), restRequest.host(),
                        restRequest.port(), restRequest.path(), restRequest.query(), restRequest.method(), restRequest.status(),
                        restRequest.sizeIn(), restRequest.sizeOut(), restRequest.contentEncodingIn(), restRequest.contentEncodingOut(),
                        restRequest.start(), restRequest.end(), restRequest.thread(), restRequest.bodyContent(), restRequest.user(), restRequest.linked(), restRequest.parent(),
                        instance.appName(), instance.os(), instance.re(), instance.address(), instance.branch(), instance.hash(), instance.version(), instance.environement())
                .join(innerJoin(instance.getView(), restRequest.instanceEnv().eq(instance.id()).and(restRequest.start().ge(instance.start()))))
                .criterias(restRequest.id().eq(id));
        return store.execute(v.compose(store), rs -> {
            if(rs.next()) {
                var request = new RestRequestWrapper();
                request.setSessionId(rs.getObject(COLUMN_PARENT, UUID.class));
                request.setId(rs.getObject(COLUMN_ID, UUID.class));
                request.setProtocol(rs.getString(COLUMN_PROTOCOL));
                request.setHost(rs.getString(COLUMN_HOST));
                request.setPort(rs.getInt(COLUMN_PORT));
                request.setPath(rs.getString(COLUMN_PATH));
                request.setQuery(rs.getString(COLUMN_QUERY));
                request.setMethod(rs.getString(COLUMN_METHOD));
                request.setStatus(rs.getShort(COLUMN_STATUS));
                request.setInDataSize(rs.getLong(COLUMN_SIZE_IN));
                request.setOutDataSize(rs.getLong(COLUMN_SIZE_OUT));
                request.setInContentEncoding(rs.getString(COLUMN_CONTENT_ENCODING_IN));
                request.setOutContentEncoding(rs.getString(COLUMN_CONTENT_ENCODING_OUT));
                request.setStart(fromNullableTimestamp(rs.getTimestamp(COLUMN_START)));
                request.setEnd(fromNullableTimestamp(rs.getTimestamp(COLUMN_END)));
                request.setThreadName(rs.getString(COLUMN_THREAD));
                request.setLinked(rs.getBoolean(COLUMN_LINKED));
                request.setAuthScheme(rs.getString(COLUMN_AUTH));
                request.setOs(rs.getString(COLUMN_OS));
                request.setRe(rs.getString(COLUMN_RE));
                request.setAddress(rs.getString(COLUMN_ADDRESS));
                request.setAppName(rs.getString(COLUMN_APP_NAME));
                request.setBodyContent(rs.getString(COLUMN_BODY_CONTENT));
                request.setBranch(rs.getString(COLUMN_BRANCH));
                request.setHash(rs.getString(COLUMN_HASH));
                request.setEnvironment(rs.getString(COLUMN_ENVIRONEMENT));
                request.setVersion(rs.getString(COLUMN_VERSION));
                request.setUser(rs.getString(COLUMN_USER));

                if(rs.next()) {
                    log.warn("multiple rest request error found for id: {}", id);
                }
                return request;
            }
            return null;
        });
    }
}
