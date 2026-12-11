package org.usf.inspect.server.erm;

import org.usf.jquery.core.Column;
import org.usf.jquery.core.ViewColumn;
import org.usf.jquery.mvc.Bind;
import org.usf.jquery.mvc.Expose;
import org.usf.jquery.mvc.Typed;

import static org.usf.inspect.server.config.constant.FieldConstant.*;
import static org.usf.jquery.core.JDBCType.UUID;
import static org.usf.jquery.core.Predicate.*;

public interface SessionEventCatalog extends SessionCatalog {

    @Bind(DH_STR)
    ViewColumn start();

    @Bind(VA_TYP)
    ViewColumn type();

    @Bind(VA_CNT)
    ViewColumn value();

    @Bind(VA_SCP)
    ViewColumn scope();

    @Bind(VA_LCT)
    ViewColumn location();

    @Bind(CD_PRN_SES)
    @Typed(UUID)
    ViewColumn sessionId();

    @Bind(CD_INS)
    @Expose(identity = "instance_env")
    @Typed(UUID)
    ViewColumn instanceEnv();

    @Expose(identity = "count_warn")
    default Column countWarn() {
        return type().toCase().when(eq("WARN"), true).compose().count();
    }

    @Expose(identity = "count_error")
    default Column countError() {
        return type().toCase().when(eq("ERROR"), true).compose().count();
    }

    @Expose(identity = "count_action")
    default Column countAction() {
        return type().toCase().when(notIn("ERROR", "WARN", "INFO"), true).compose().count();
    }

    @Expose(identity = "fnc_type")
    default Column fncType() {
        return type()
                .toCase()
                .when(in("Initialisation","Click","Dblclick","Scroll","Scrollend","Change","Tab-focus","Tab-blur","Zoom","Resize"), "user")
                .when(in("ERROR", "WARN", "INFO"), "log").compose();
    }
}
