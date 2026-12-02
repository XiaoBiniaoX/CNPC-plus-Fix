package top.cnpcplus.transport;

/** Reports transport editor failures. */
public final class TransportLog {
    private TransportLog() {}

    /** 仅用于真实异常，不要拿来做操作日志。 */
    public static void error(String msg) {
        try {
            noppes.npcs.shared.common.util.LogWriter.error(msg);
        } catch (Throwable ignored) {
        }
        try {
            org.slf4j.LoggerFactory.getLogger("cnpcplus").error(msg);
        } catch (Throwable ignored) {
        }
    }
}
