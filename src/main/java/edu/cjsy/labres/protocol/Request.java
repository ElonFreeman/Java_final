package edu.cjsy.labres.protocol;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import edu.cjsy.labres.exception.ValidationException;
import edu.cjsy.labres.util.TimeUtil;
import java.time.LocalDateTime;

/**
 * 客户端请求：{@code {"action":"RESERVE","token":"...","data":{...}}}。
 * 提供带校验的参数读取方法，缺失或类型错误统一抛出 ValidationException。
 */
public class Request {

    private String action;
    private String token;
    private JsonObject data;

    public Request() {
    }

    public Request(String action, String token, JsonObject data) {
        this.action = action;
        this.token = token;
        this.data = data;
    }

    public String action() {
        return action;
    }

    public String token() {
        return token;
    }

    public JsonObject data() {
        return data;
    }

    public String requireString(String key) {
        return element(key).getAsString();
    }

    public String optionalString(String key) {
        JsonElement el = find(key);
        return el == null ? null : el.getAsString();
    }

    public long requireLong(String key) {
        return parseLong(key, element(key));
    }

    public Long optionalLong(String key) {
        JsonElement el = find(key);
        return el == null ? null : parseLong(key, el);
    }

    public int requireInt(String key) {
        JsonElement el = element(key);
        try {
            return el.getAsInt();
        } catch (RuntimeException e) {
            throw new ValidationException("参数格式错误：" + key);
        }
    }

    public LocalDateTime requireTime(String key) {
        return TimeUtil.parse(requireString(key));
    }

    private JsonElement element(String key) {
        JsonElement el = find(key);
        if (el == null) {
            throw new ValidationException("缺少参数：" + key);
        }
        return el;
    }

    private JsonElement find(String key) {
        if (data == null) {
            return null;
        }
        JsonElement el = data.get(key);
        return (el == null || el.isJsonNull()) ? null : el;
    }

    private long parseLong(String key, JsonElement el) {
        try {
            return el.getAsLong();
        } catch (RuntimeException e) {
            throw new ValidationException("参数格式错误：" + key);
        }
    }
}
