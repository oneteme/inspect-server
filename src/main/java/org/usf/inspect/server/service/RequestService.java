package org.usf.inspect.server.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.usf.inspect.ExceptionTrace;
import org.usf.inspect.SessionEventMask;
import org.usf.inspect.StackTraceRow;
import org.usf.inspect.server.Utils;
import org.usf.inspect.server.dao.RequestDao;
import org.usf.inspect.server.erm.*;
import org.usf.inspect.server.mapper.Mappers;
import org.usf.inspect.server.model.Architecture;
import org.usf.inspect.server.model.RequestType;
import org.usf.inspect.server.model.Session;
import org.usf.inspect.server.model.wrapper.*;
import org.usf.jquery.core.Column;
import org.usf.jquery.core.QueryComposer;
import org.usf.jquery.core.ViewColumn;
import org.usf.jquery.mvc.StoreManager;

import static org.usf.inspect.server.erm.ViewRegistryConstant.*;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.function.Supplier;

import static java.sql.Timestamp.from;
import static java.util.UUID.fromString;
import static java.util.function.Function.identity;
import static java.util.stream.Collectors.toMap;
import static org.usf.inspect.server.Utils.*;
import static org.usf.inspect.util.ExecutorServiceWrapper.wrap;
import static org.usf.jquery.core.Join.innerJoin;
import static org.usf.jquery.core.Mappers.toListMapper;

@Slf4j
@Service
@RequiredArgsConstructor
public class RequestService {

    private final RequestDao dao;
    private final ExecutorService executorService = wrap(virtualThreadExecutor("inspect-tree", 10));

    public Session getMainTree(UUID id)  {
        return getTree(id, () -> requireSingle(getMainSessions(id)), "no main session found");
    }

    public Session getRestTree(UUID id)  {
        return getTree(id, () -> requireSingle(getRestSessions(Collections.singletonList(id), null)), "no rest session found");
    }

    private Session getTree(UUID id, Supplier<Session> sessionSupplier, String errorMessage)  {
        var session = sessionSupplier.get();
        if(session != null) {
            updateSessionsForTree(dao.selectChildsById(id, session.getStart()), session);
            return session;
        }
        throw new NoSuchElementException(errorMessage);
    }

    public List<Architecture> createArchitecture(Instant start, Instant end, String[] namespaces){
        InspectStore store = StoreManager.getInstance().getStore(InspectStore.class);
        MainSessionCatalog mainSession = store.mainSession();
        RestSessionCatalog restSession = store.restSession();
        RestSessionCatalog restSessionFork = (RestSessionCatalog) store.restSession().mirror();
        RestRequestCatalog restRequest = store.restRequest();
        DatabaseRequestCatalog databaseRequest = store.databaseRequest();
        FtpRequestCatalog ftpRequest = store.ftpRequest();
        SmtpRequestCatalog smtpRequest = store.smtpRequest();
        LdapRequestCatalog ldapRequest = store.ldapRequest();
        InstanceCatalog instance = store.instance();
        InstanceCatalog instanceFork = (InstanceCatalog) store.instance().mirror();
        var q = new QueryComposer()
                .columns(
                        databaseRequest.db().as(COLUMN_NAME), databaseRequest.schema().as(COLUMN_SCHEMA),
                        instance.appName(),
                        Column.constant("JDBC").as(COLUMN_TYPE),
                        Column.constant("REST").as(COLUMN_SOURCE)
                )
                .distinct(true)
                .joins(restSession.instance().getJoins())
                .joins(restSession.databaseRequest().getJoins())         
                .criterias(
                        restSession.start().ge(from(start)),
                        restSession.end().lt(from(end)),
                        databaseRequest.db().notNull().or(databaseRequest.schema().notNull()),
                        databaseRequest.start().ge(from(start)),
                        instance.namespace().in(namespaces)
                );
        var q2 = new QueryComposer()
                .columns(
                        ftpRequest.host().as("name"), Column.constant("").as(COLUMN_SCHEMA),
                        instance.appName(),
                        Column.constant("FTP").as(COLUMN_TYPE),
                        Column.constant("REST").as(COLUMN_SOURCE)
                )
                .distinct(true)
                .joins(restSession.instance().getJoins())
                .joins(restSession.ftpRequest().getJoins())
                .criterias(
                        restSession.start().ge(from(start)),
                        restSession.end().lt(from(end)),
                        ftpRequest.host().notNull(),
                        ftpRequest.start().ge(from(start)),
                        instance.namespace().in(namespaces)
                )
                .compose(store).asUnion(true);
        var q3 =  new QueryComposer()
                .columns(
                        smtpRequest.host().as("name"), Column.constant("").as(COLUMN_SCHEMA),
                        instance.appName(),
                        Column.constant("SMTP").as(COLUMN_TYPE),
                        Column.constant("REST").as(COLUMN_SOURCE)
                )
                .distinct(true)
                .joins(restSession.instance().getJoins())
                .joins(restSession.smtpRequest().getJoins())
                .criterias(
                        restSession.start().ge(from(start)),
                        restSession.end().lt(from(end)),
                        smtpRequest.host().notNull(),
                        smtpRequest.start().ge(from(start)),
                        instance.namespace().in(namespaces)
                ).compose(store).asUnion(true);
        var q4 = new QueryComposer()
                .columns(
                        ldapRequest.host().as("name"), Column.constant("").as(COLUMN_SCHEMA),
                        instance.appName(),
                        Column.constant("LDAP").as(COLUMN_TYPE),
                        Column.constant("REST").as(COLUMN_SOURCE)
                )
                .distinct(true)
                .joins(
                        restSession.instance().getJoins())
                .joins(
                        restSession.ldapRequest().getJoins()
                )
                .criterias(
                        restSession.start().ge(from(start)),
                        restSession.end().lt(from(end)),
                        ldapRequest.host().notNull(),
                        ldapRequest.start().ge(from(start)),
                        instance.namespace().in(namespaces)
                ).compose(store).asUnion(true);
        var q5 = new QueryComposer()
                .columns(
                        instanceFork.appName().as("name"), Column.constant("").as(COLUMN_SCHEMA),
                        instance.appName(),
                        Column.constant("REST").as(COLUMN_TYPE),
                        Column.constant("REST").as(COLUMN_SOURCE)
                )
                .distinct(true)
                .joins(
                        innerJoin(restRequest.getView(), restSession.id().eq(restRequest.parent())),
                        innerJoin(instance.getView(), restSession.instanceEnv().eq(instance.id())),
                        innerJoin(restSessionFork.getView(), restRequest.id().eq(restSessionFork.id())),
                        innerJoin(instanceFork.getView(), restSessionFork.instanceEnv().eq(instanceFork.id()))
                )
                .criterias(
                        restSession.start().ge(from(start)),
                        restSession.end().lt(from(end)),
                        restRequest.start().ge(from(start)),
                        instance.namespace().in(namespaces)
                ).compose(store).asUnion(true);
        var q6 = new QueryComposer()
                .columns(
                        instanceFork.appName().as(COLUMN_NAME), Column.constant("").as(COLUMN_SCHEMA),
                        instance.appName(),
                        Column.constant("VIEW").as(COLUMN_TYPE),
                        mainSession.type().as(COLUMN_SOURCE)
                )
                .distinct(true)
                .joins(
                        innerJoin(restRequest.getView(), mainSession.id().eq(restRequest.parent())),
                        innerJoin(instance.getView(), mainSession.instanceEnv().eq(instance.id())),
                        innerJoin(restSession.getView(), restRequest.id().eq(restSession.id())),
                        innerJoin(instanceFork.getView(), restSession.instanceEnv().eq(instanceFork.id()))
                )
                .criterias(
                        mainSession.start().ge(from(start)),
                        mainSession.end().lt(from(end)),
                        mainSession.type().eq("VIEW"),
                        restRequest.start().ge(from(start)),
                        instance.namespace().in(namespaces)
                ).compose(store).asUnion(true);
        return store.execute(q.unions(q2, q3, q4, q5, q6).compose(store), rs -> {
            Map<String, List<Architecture>> map = new HashMap<>();
            Map<String, String> sourceMap = new HashMap<>();
            while(rs.next()) {
                var key = rs.getString(COLUMN_APP_NAME);
                var type = rs.getString(COLUMN_TYPE);
                var source = rs.getString(COLUMN_SOURCE);
                if(!map.containsKey(key)) {
                    map.put(key, new ArrayList<>());
                    sourceMap.put(key, source);
                }
                map.get(key).add(new Architecture(rs.getString(COLUMN_NAME), rs.getString(COLUMN_SCHEMA), type, null));
            }
            return map.entrySet().stream().map(entry -> new Architecture(entry.getKey(), null, sourceMap.get(entry.getKey()), entry.getValue())).toList();
        });
    }

    public Map<String, String> getSessionParent(RequestType requestType2, String childId) {
        InspectStore store = StoreManager.getInstance().getStore(InspectStore.class);

        record IdAndParent(ViewColumn id, ViewColumn parent) {}

        var cols = switch (requestType2) {
            case rest -> { var r = store.restRequest();      yield new IdAndParent(r.id(), r.parent()); }
            case jdbc -> { var r = store.databaseRequest();  yield new IdAndParent(r.id(), r.parent()); }
            case ftp  -> { var r = store.ftpRequest();       yield new IdAndParent(r.id(), r.parent()); }
            case smtp -> { var r = store.smtpRequest();      yield new IdAndParent(r.id(), r.parent()); }
            case ldap -> { var r = store.ldapRequest();      yield new IdAndParent(r.id(), r.parent()); }
            default   -> throw new IllegalArgumentException("Unsupported request type for parent lookup: " + requestType2);
        };

        String prnt = store.execute(
            new QueryComposer()
                .columns(cols.parent())
                .criteria(cols.id().eq(fromString(childId)))
                .compose(store),
            rs -> rs.next() ? rs.getString(cols.parent().getTag()) : null
        );

        if (prnt != null) {
            RestSessionCatalog restSession = store.restSession();
            String res = store.execute(
                new QueryComposer()
                    .columns(restSession.id())
                    .criteria(restSession.id().eq(fromString(prnt)))
                    .compose(store),
                rs -> rs.next() ? rs.getString(restSession.id().getTag()) : null
            );
            if (res != null) {
                return Map.of("id", res, COLUMN_TYPE, "rest");
            }

            MainSessionCatalog mainSession = store.mainSession();
            return store.execute(
                new QueryComposer()
                    .columns(mainSession.id(), mainSession.type())
                    .criteria(mainSession.id().eq(fromString(prnt)))
                    .compose(store),
                rs -> rs.next()
                    ? Map.of("id", rs.getString(mainSession.id().getTag()), COLUMN_TYPE, rs.getString(mainSession.type().getTag()))
                    : Collections.emptyMap()
            );
        }
        return Collections.emptyMap();
    }


    private void updateSessionsForTree(Collection<UUID> ids, Session parent)  {
        var start = parent.getStart().minusSeconds(1);
        var sessions = Utils.isEmpty(ids) ? new ArrayList<Session>() : getRestSessions(ids, start);
        sessions.add(parent);
        var reqMap = sessions.stream().collect(toMap(Session::getId, identity()));

        // Déterminer les types de requêtes présents via le mask combiné
        var combinedMask = 0;
        for (var s : sessions) {
            combinedMask |= s.getRequestsMask();
        }
        var futures = new ArrayList<CompletableFuture<?>>();
        if (SessionEventMask.REST.is(combinedMask)) {
            futures.add(CompletableFuture.runAsync(() -> getRestRequestsCompleteForParent(reqMap.keySet(), start).forEach(r -> {
                reqMap.get(r.getSessionId()).getRestRequests().add(r);
                r.setRemoteTrace((RestSessionWrapper) reqMap.get(r.getId()));
            }), executorService));
        }
        if (SessionEventMask.FTP.is(combinedMask)) {
            futures.add(CompletableFuture.runAsync(() -> getFtpRequestsComplete(reqMap.keySet(), start).forEach(q -> reqMap.get(q.getSessionId()).getFtpRequests().add(q)), executorService));
        }
        if (SessionEventMask.SMTP.is(combinedMask)) {
            futures.add(CompletableFuture.runAsync(() -> getSmtpRequestsComplete(reqMap.keySet(), start).forEach(q -> reqMap.get(q.getSessionId()).getMailRequests().add(q)), executorService));
        }
        if (SessionEventMask.LDAP.is(combinedMask)) {
            futures.add(CompletableFuture.runAsync(() -> getLdapRequestsComplete(reqMap.keySet(), start).forEach(q -> reqMap.get(q.getSessionId()).getLdapRequests().add(q)), executorService));
        }
        if (SessionEventMask.JDBC.is(combinedMask)) {
            getDatabaseRequestsComplete(reqMap.keySet(), start).forEach(q -> reqMap.get(q.getSessionId()).getDatabaseRequests().add(q));
        }
        CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new)).join();
    }

    private List<Session> getRestSessions(Collection<UUID> ids, Instant start)  { // remove if possible after optimizing tree
        if (ids.isEmpty()) {
            return new ArrayList<>();
        }
        InspectStore store = StoreManager.getInstance().getStore(InspectStore.class);
        RestSessionCatalog restSession = store.restSession();
        InstanceCatalog instance =  store.instance();
        var v = new QueryComposer()
                .columns(
                        restSession.id(), restSession.apiName(), restSession.method(), restSession.protocol(), restSession.host(), restSession.port(),
                        restSession.path(), restSession.query(), restSession.media(), restSession.auth(), restSession.status(), restSession.sizeIn(), restSession.sizeOut(),
                        restSession.contentEncodingIn(), restSession.contentEncodingOut(), restSession.start(), restSession.end(), restSession.thread(), restSession.mask(), restSession.user(), restSession.userAgt(), restSession.cacheControl(), restSession.instanceEnv(),
                        instance.appName(), instance.os(), instance.re(), instance.address()
                )
                .joins(restSession.instance().getJoins())
                .criteria(restSession.id().in(ids.stream().toArray(UUID[]::new)).and(restSession.start().ge(instance.start())));
        if (start != null) {
            v.criteria(restSession.start().ge(from(start)));
        }
        return store.execute(v.compose(store), rs -> {
            List<Session> sessions = new ArrayList<>();
            while (rs.next()) {
                RestSessionWrapper session = new RestSessionWrapper();
                session.setId(rs.getObject(COLUMN_ID, UUID.class));
                session.setMethod(rs.getString(COLUMN_METHOD));
                session.setProtocol(rs.getString(COLUMN_PROTOCOL));
                session.setHost(rs.getString(COLUMN_HOST));
                session.setPort(rs.getInt(COLUMN_PORT));
                session.setPath(rs.getString(COLUMN_PATH));
                session.setQuery(rs.getString(COLUMN_QUERY));
                session.setContentType((rs.getString(COLUMN_MEDIA)));
                session.setAuthScheme((rs.getString(COLUMN_AUTH)));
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
                if(SessionEventMask.JDBC.is(session.getRequestsMask())) {
                    session.setDatabaseRequests(new ArrayList<>());
                }
                if(SessionEventMask.LOCAL.is(session.getRequestsMask())) {
                    session.setLocalRequests(new ArrayList<>());
                }
                if(SessionEventMask.REST.is(session.getRequestsMask())) {
                    session.setRestRequests(new ArrayList<>());
                }
                if(SessionEventMask.FTP.is(session.getRequestsMask())) {
                    session.setFtpRequests(new ArrayList<>());
                }
                if(SessionEventMask.SMTP.is(session.getRequestsMask())) {
                    session.setMailRequests(new ArrayList<>());
                }
                if(SessionEventMask.LDAP.is(session.getRequestsMask())) {
                    session.setLdapRequests(new ArrayList<>());
                }
                sessions.add(session);
            }
            return sessions;
        });
    }

    private List<Session> getMainSessions(UUID id) {
        InspectStore store = StoreManager.getInstance().getStore(InspectStore.class);
        MainSessionCatalog mainSession = store.mainSession();
        InstanceCatalog instance =  store.instance();
        var v = new QueryComposer()
                .columns(
                        mainSession.id(), mainSession.name(), mainSession.start(), mainSession.end(), mainSession.type(), mainSession.location(), mainSession.thread(),
                        mainSession.mask(), mainSession.user(), mainSession.instanceEnv(),
                        instance.appName(), instance.os(), instance.re(), instance.address()
                )
                .joins(mainSession.instance().getJoins())
                .criteria(mainSession.id().eq(id)).compose(store);

        return store.execute(v, rs -> {
            List<Session> sessions = new ArrayList<>();
            while(rs.next()) {
                MainSessionWrapper main = new MainSessionWrapper();
                main.setId(rs.getObject(COLUMN_ID, java.util.UUID.class));
                main.setName(rs.getString(COLUMN_NAME));
                main.setStart(fromNullableTimestamp(rs.getTimestamp(COLUMN_START)));
                main.setEnd(fromNullableTimestamp(rs.getTimestamp(COLUMN_END)));
                main.setType(rs.getString(COLUMN_TYPE));
                main.setLocation(rs.getString(COLUMN_LOCATION));
                main.setThreadName(rs.getString(COLUMN_THREAD));
                main.setAppName(rs.getString(COLUMN_APP_NAME));
                main.setOs(rs.getString(COLUMN_OS));
                main.setRe(rs.getString(COLUMN_RE));
                main.setAddress(rs.getString(COLUMN_ADDRESS));
                main.setUser(rs.getString(COLUMN_USER));
                main.setInstanceId(rs.getObject(COLUMN_INSTANCE_ENV, java.util.UUID.class));
                main.setRequestsMask(rs.getInt(COLUMN_MASK));
                if(SessionEventMask.JDBC.is(main.getRequestsMask())) {
                    main.setDatabaseRequests(new ArrayList<>());
                }
                if(SessionEventMask.LOCAL.is(main.getRequestsMask())) {
                    main.setLocalRequests(new ArrayList<>());
                }
                if(SessionEventMask.REST.is(main.getRequestsMask())) {
                    main.setRestRequests(new ArrayList<>());
                }
                if(SessionEventMask.FTP.is(main.getRequestsMask())) {
                    main.setFtpRequests(new ArrayList<>());
                }
                if(SessionEventMask.SMTP.is(main.getRequestsMask())) {
                    main.setMailRequests(new ArrayList<>());
                }
                if(SessionEventMask.LDAP.is(main.getRequestsMask())) {
                    main.setLdapRequests(new ArrayList<>());
                }
                sessions.add(main);
            }
            return sessions;
        });
    }

    private List<RestRequestWrapper> getRestRequestsCompleteForParent(Collection<UUID> ids, Instant start)  { //use criteria
        InspectStore store = StoreManager.getInstance().getStore(InspectStore.class);
        RestRequestCatalog restRequest = store.restRequest();
        ExceptionCatalog exception =  store.exception();

        var v = new QueryComposer()
                .columns(
                        restRequest.id(), restRequest.protocol(), restRequest.auth(), restRequest.host(), restRequest.port(), restRequest.path(), restRequest.query(), restRequest.method(),
                        restRequest.status(), restRequest.sizeIn(), restRequest.sizeOut(), restRequest.contentEncodingIn(), restRequest.contentEncodingOut(), restRequest.start(), restRequest.end(), restRequest.thread(),
                        restRequest.linked(), restRequest.parent()
                )
                .criteria(restRequest.parent().in(ids.toArray(new UUID[0])));
        if(start != null) {
            v.criteria(restRequest.start().ge(start));
        }
        v.order(restRequest.start().order());
        return  store.execute(v.compose(store), rs -> {
            List<RestRequestWrapper> outs = new ArrayList<>();
            while (rs.next()) {
                RestRequestWrapper out = new RestRequestWrapper();
                out.setSessionId(rs.getObject(COLUMN_PARENT, UUID.class));
                out.setId(rs.getObject(COLUMN_ID, UUID.class));
                out.setProtocol(rs.getString(COLUMN_PROTOCOL));
                out.setHost(rs.getString(COLUMN_HOST));
                out.setPort(rs.getInt(COLUMN_PORT));
                out.setPath(rs.getString(COLUMN_PATH));
                out.setQuery(rs.getString(COLUMN_QUERY));
                out.setMethod(rs.getString(COLUMN_METHOD));
                out.setStatus(rs.getShort(COLUMN_STATUS));
                out.setInDataSize(rs.getLong(COLUMN_SIZE_IN));
                out.setOutDataSize(rs.getLong(COLUMN_SIZE_OUT));
                out.setInContentEncoding(rs.getString(COLUMN_CONTENT_ENCODING_IN));
                out.setOutContentEncoding(rs.getString(COLUMN_CONTENT_ENCODING_OUT));
                out.setStart(fromNullableTimestamp(rs.getTimestamp(COLUMN_START)));
                out.setEnd(fromNullableTimestamp(rs.getTimestamp(COLUMN_END)));
                out.setThreadName(rs.getString(COLUMN_THREAD));
                out.setLinked(rs.getBoolean(COLUMN_LINKED));
                out.setAuthScheme(rs.getString(COLUMN_AUTH));
                outs.add(out);
            }
            return outs;
        });
    }

    private List<DatabaseRequestWrapper> getDatabaseRequestsComplete(Collection<UUID> ids, Instant start)  {
        InspectStore store = StoreManager.getInstance().getStore(InspectStore.class);
        DatabaseRequestCatalog databaseRequest = store.databaseRequest();

        var v = new QueryComposer()
                .columns(
                        databaseRequest.id(), databaseRequest.host(), databaseRequest.port(), databaseRequest.db(), databaseRequest.start(), databaseRequest.end(),
                        databaseRequest.user(), databaseRequest.thread(), databaseRequest.driver(), databaseRequest.dbName(), databaseRequest.dbVersion(), databaseRequest.command(),
                        databaseRequest.schema(),databaseRequest.status(), databaseRequest.parent()
                )
                .criteria(databaseRequest.parent().in(ids.toArray(new UUID[0])));
        if (start != null) {
            v.criteria(databaseRequest.start().ge(from(start)));
        }
        v.orders(databaseRequest.start().order());
        return  store.execute(v.compose(store), rs -> {
            List<DatabaseRequestWrapper> outs = new ArrayList<>();
            while (rs.next()) {
                DatabaseRequestWrapper out = new DatabaseRequestWrapper();
                out.setSessionId(rs.getObject(COLUMN_PARENT, UUID.class));
                out.setId(rs.getObject(COLUMN_ID, UUID.class));
                out.setHost(rs.getString(COLUMN_HOST));
                out.setPort(rs.getInt(COLUMN_PORT));
                out.setName(rs.getString(COLUMN_DB));
                out.setStart(fromNullableTimestamp(rs.getTimestamp(COLUMN_START)));
                out.setEnd(fromNullableTimestamp(rs.getTimestamp(COLUMN_END)));
                out.setUser(rs.getString(COLUMN_USER));
                out.setThreadName(rs.getString(COLUMN_THREAD));
                out.setDriverVersion(rs.getString(COLUMN_DRIVER));
                out.setProductName(rs.getString(COLUMN_DB_NAME));
                out.setProductVersion(rs.getString(COLUMN_DB_VERSION));
                out.setStatus(rs.getShort(COLUMN_STATUS));
                out.setActions(new ArrayList<>());
                out.setCommand(rs.getString(COLUMN_COMMAND));
                out.setSchema(rs.getString(COLUMN_SCHEMA));
                outs.add(out);
            }
            return outs;
        });
    }

    private List<FtpRequestWrapper> getFtpRequestsComplete(Collection<UUID> ids, Instant start) {
        InspectStore store = StoreManager.getInstance().getStore(InspectStore.class);
        FtpRequestCatalog ftpRequest = store.ftpRequest();

        var v = new QueryComposer()
                .columns(
                        ftpRequest.id(), ftpRequest.host(), ftpRequest.port(), ftpRequest.protocol(), ftpRequest.serverVersion(), ftpRequest.clientVersion(),
                        ftpRequest.start(), ftpRequest.end(), ftpRequest.command(), ftpRequest.user(), ftpRequest.thread(), ftpRequest.status(), ftpRequest.parent()
                )
                .criteria(ftpRequest.parent().in(ids.toArray(new UUID[0])));
        if (start != null) {
            v.criteria(ftpRequest.start().ge(from(start)));
        }
        v.orders(ftpRequest.start().order());
        return store.execute(v.compose(store), rs -> {
            List<FtpRequestWrapper> outs = new ArrayList<>();
            while (rs.next()) {
                FtpRequestWrapper out = new FtpRequestWrapper();
                out.setSessionId(rs.getObject(COLUMN_PARENT, UUID.class));
                out.setId(rs.getObject(COLUMN_ID, UUID.class));
                out.setHost(rs.getString(COLUMN_HOST));
                out.setPort(rs.getInt(COLUMN_PORT));
                out.setProtocol(rs.getString(COLUMN_PROTOCOL));
                out.setServerVersion(rs.getString(COLUMN_SERVER_VERSION));
                out.setClientVersion(rs.getString(COLUMN_CLIENT_VERSION));
                out.setStart(fromNullableTimestamp(rs.getTimestamp(COLUMN_START)));
                out.setEnd(fromNullableTimestamp(rs.getTimestamp(COLUMN_END)));
                out.setCommand(rs.getString(COLUMN_COMMAND));
                out.setUser(rs.getString(COLUMN_USER));
                out.setThreadName(rs.getString(COLUMN_THREAD));
                out.setStatus(rs.getShort(COLUMN_STATUS));
                out.setActions(new ArrayList<>());
                outs.add(out);
            }
            return outs;
        });
    }

    private List<MailRequestWrapper> getSmtpRequestsComplete(Collection<UUID> ids, Instant start) {
        InspectStore store = StoreManager.getInstance().getStore(InspectStore.class);
        SmtpRequestCatalog smtpRequest = store.smtpRequest();

        var v = new QueryComposer()
                .columns(
                        smtpRequest.id(), smtpRequest.host(), smtpRequest.port(), smtpRequest.start(), smtpRequest.end(), smtpRequest.command(), smtpRequest.user(), smtpRequest.thread(), smtpRequest.status(), smtpRequest.parent()
                )
                .criteria(smtpRequest.parent().in(ids.toArray(new UUID[0])));
        if (start != null) {
            v.criteria(smtpRequest.start().ge(start));
        }
        v.orders(smtpRequest.start().order());
        return store.execute(v.compose(store), rs -> {
            List<MailRequestWrapper> outs = new ArrayList<>();
            while (rs.next()) {
                MailRequestWrapper out = new MailRequestWrapper();
                out.setSessionId(rs.getObject(COLUMN_PARENT, UUID.class));
                out.setId(rs.getObject(COLUMN_ID, UUID.class));
                out.setHost(rs.getString(COLUMN_HOST));
                out.setPort(rs.getInt(COLUMN_PORT));
                out.setStart(fromNullableTimestamp(rs.getTimestamp(COLUMN_START)));
                out.setEnd(fromNullableTimestamp(rs.getTimestamp(COLUMN_END)));
                out.setCommand(rs.getString(COLUMN_COMMAND));
                out.setUser(rs.getString(COLUMN_USER));
                out.setThreadName(rs.getString(COLUMN_THREAD));
                out.setStatus(rs.getShort(COLUMN_STATUS));
                out.setActions(new ArrayList<>());
                outs.add(out);
            }
            return outs;
        });
    }

    private List<DirectoryRequestWrapper> getLdapRequestsComplete(Collection<UUID> ids, Instant start) {
        InspectStore store = StoreManager.getInstance().getStore(InspectStore.class);
        LdapRequestCatalog ldapRequest = store.ldapRequest();

        var v = new QueryComposer()
                .columns(
                        ldapRequest.id(), ldapRequest.host(), ldapRequest.port(), ldapRequest.protocol(), ldapRequest.start(), ldapRequest.end(), ldapRequest.command(), ldapRequest.user(), ldapRequest.thread(), ldapRequest.status(), ldapRequest.parent()
                )
                .criteria(ldapRequest.parent().in(ids.toArray(new UUID[0])));
        if (start != null) {
            v.criteria(ldapRequest.start().ge(start));
        }
        v.orders(ldapRequest.start().order());
        return store.execute(v.compose(store), rs -> {
            List<DirectoryRequestWrapper> outs = new ArrayList<>();
            while (rs.next()) {
                DirectoryRequestWrapper out = new DirectoryRequestWrapper();
                out.setSessionId(rs.getObject(COLUMN_PARENT, UUID.class));
                out.setId(rs.getObject(COLUMN_ID, UUID.class));
                out.setHost(rs.getString(COLUMN_HOST));
                out.setPort(rs.getInt(COLUMN_PORT));
                out.setProtocol(rs.getString(COLUMN_PROTOCOL));
                out.setStart(fromNullableTimestamp(rs.getTimestamp(COLUMN_START)));
                out.setEnd(fromNullableTimestamp(rs.getTimestamp(COLUMN_END)));
                out.setCommand(rs.getString(COLUMN_COMMAND));
                out.setUser(rs.getString(COLUMN_USER));
                out.setThreadName(rs.getString(COLUMN_THREAD));
                out.setStatus(rs.getShort(COLUMN_STATUS));
                out.setActions(new ArrayList<>());
                outs.add(out);
            }
            return outs;
        });
    }

    public Collection<String> getRequestHosts(RequestType requestType, String namespace, Instant start, Instant end){
        InspectStore store = StoreManager.getInstance().getStore(InspectStore.class);
        RequestCatalog request = requestType.getColFn().apply(store);
        InstanceCatalog instance = store.instance();
        var v = new QueryComposer()
                .distinct(true)
                .columns(request.host())
                .joins(request.instance().getJoins())
                .criterias(
                        request.start().ge(start).and(request.start().lt(end)),
                        instance.namespace().eq(namespace)
                )
                .order(request.host().order());
        return store.execute(v.compose(store), toListMapper((rs, row) -> rs.getString(COLUMN_HOST)));
    }

    public Collection<String> getRequestSchema(String namespace, Instant start, Instant end, String host){
        InspectStore store = StoreManager.getInstance().getStore(InspectStore.class);
        DatabaseRequestCatalog databaseRequest = store.databaseRequest();
        InstanceCatalog instance = store.instance();

        var v = new QueryComposer()
                .distinct(true)
                .columns(databaseRequest.schema())
                .joins(databaseRequest.instance().getJoins())
                .criterias(
                        databaseRequest.start().ge(start).and(databaseRequest.start().lt(end)).and(databaseRequest.host().eq(host)),
                        instance.namespace().eq(namespace)
                );
        return store.execute(v.compose(store), toListMapper((rs, row) -> rs.getString(COLUMN_SCHEMA)));
    }

    public static ExceptionTrace getExceptionInfoIfNotNull(String className, String message, StackTraceRow[] stackTraceRows) {
        return Mappers.getExceptionInfoIfNotNull(className, message, stackTraceRows);
    }

    public List<Map<String, Object>> getDatabaseSize() {
        return dao.getDatabaseSize();
    }

    public List<Map<String, Object>> getTablesSize() {
        return dao.getTablesSize();
    }
}
