package edu.cjsy.labres.protocol;

/** 服务端统一响应：{@code {"success":true,"code":"OK","message":"...","data":...}}。 */
public class Response {

    private boolean success;
    private String code;
    private String message;
    private Object data;

    public Response() {
    }

    private Response(boolean success, String code, String message, Object data) {
        this.success = success;
        this.code = code;
        this.message = message;
        this.data = data;
    }

    public static Response ok(String message, Object data) {
        return new Response(true, "OK", message, data);
    }

    public static Response error(String code, String message) {
        return new Response(false, code, message, null);
    }

    public boolean isSuccess() {
        return success;
    }

    public String getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }

    public Object getData() {
        return data;
    }
}
