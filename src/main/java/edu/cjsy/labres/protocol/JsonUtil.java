package edu.cjsy.labres.protocol;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

/** JSON 编解码工具（行分隔 JSON 协议，关闭 HTML 转义以保留中文字符）。 */
public final class JsonUtil {

    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    private JsonUtil() {
    }

    public static Gson gson() {
        return GSON;
    }
}
