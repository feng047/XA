package me.teble.xposed.autodaily.hook.oidb.cmd;

import com.tencent.mobileqq.pb.MessageMicro;
import com.tencent.mobileqq.pb.PBEnumField;
import com.tencent.mobileqq.pb.PBField;

/** Fields used by the rc8 membership check-in flow. Unknown response fields are ignored. */
public final class VipSignInProto {
    public static final class Query extends MessageMicro<Query> {
        static final FieldMap __fieldMap__ = initFieldMap(new int[]{8}, new String[]{"scene"}, new Object[]{0}, Query.class);
        public final PBEnumField scene = PBField.initEnum(0);
    }
    public static final class Status extends MessageMicro<Status> {
        static final FieldMap __fieldMap__ = initFieldMap(new int[]{40}, new String[]{"status"}, new Object[]{0}, Status.class);
        public final PBEnumField status = PBField.initEnum(0);
    }
    public static final class Sign extends MessageMicro<Sign> {
        static final FieldMap __fieldMap__ = initFieldMap(new int[]{8,16}, new String[]{"scene","action"}, new Object[]{0,0}, Sign.class);
        public final PBEnumField scene = PBField.initEnum(0);
        public final PBEnumField action = PBField.initEnum(0);
    }
    public static final class Result extends MessageMicro<Result> {
        static final FieldMap __fieldMap__ = initFieldMap(new int[]{8}, new String[]{"result"}, new Object[]{0}, Result.class);
        public final PBEnumField result = PBField.initEnum(0);
    }
}
