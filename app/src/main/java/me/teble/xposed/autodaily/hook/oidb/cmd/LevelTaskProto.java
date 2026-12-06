package me.teble.xposed.autodaily.hook.oidb.cmd;

import com.tencent.mobileqq.pb.MessageMicro;
import com.tencent.mobileqq.pb.PBField;
import com.tencent.mobileqq.pb.PBInt32Field;
import com.tencent.mobileqq.pb.PBStringField;

/** Wire schema reconstructed from the supplied rc8 APK. */
public final class LevelTaskProto {
    public static final class VideoRequest extends MessageMicro<VideoRequest> {
        static final FieldMap __fieldMap__ = initFieldMap(new int[]{8}, new String[]{"taskType"}, new Object[]{0}, VideoRequest.class);
        public final PBInt32Field taskType = PBField.initInt32(0);
    }
    public static final class EmptyReply extends MessageMicro<EmptyReply> {
        static final FieldMap __fieldMap__ = initFieldMap(new int[]{}, new String[]{}, new Object[]{}, EmptyReply.class);
    }
    public static final class ReadRequest extends MessageMicro<ReadRequest> {
        static final FieldMap __fieldMap__ = initFieldMap(new int[]{8,16,26}, new String[]{"version","type","json"}, new Object[]{0,0,""}, ReadRequest.class);
        public final PBInt32Field version = PBField.initInt32(0);
        public final PBInt32Field type = PBField.initInt32(0);
        public final PBStringField json = PBField.initString("");
    }
    public static final class ReadReply extends MessageMicro<ReadReply> {
        static final FieldMap __fieldMap__ = initFieldMap(new int[]{8,16,24,34}, new String[]{"version","type","ret","json"}, new Object[]{0,0,0,""}, ReadReply.class);
        public final PBInt32Field version = PBField.initInt32(0);
        public final PBInt32Field type = PBField.initInt32(0);
        public final PBInt32Field ret = PBField.initInt32(0);
        public final PBStringField json = PBField.initString("");
    }
}
