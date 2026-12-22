package edu.cjsy.labres.server;

import edu.cjsy.labres.domain.Role;
import edu.cjsy.labres.domain.User;
import edu.cjsy.labres.exception.AuthException;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** 登录会话管理：线程安全 Map 保存 token → 会话快照，支持多客户端并发访问。 */
public class SessionManager {

    public record Session(String token, long userId, String username, String realName, Role role,
                          LocalDateTime loginAt) {
    }

    private final ConcurrentHashMap<String, Session> sessions = new ConcurrentHashMap<>();

    public Session create(User user) {
        String token = UUID.randomUUID().toString().replace("-", "");
        Session session = new Session(token, user.getId(), user.getUsername(), user.getRealName(),
                user.role(), LocalDateTime.now());
        sessions.put(token, session);
        return session;
    }

    public Session require(String token) {
        if (token == null || token.isBlank()) {
            throw new AuthException("请先登录");
        }
        Session session = sessions.get(token);
        if (session == null) {
            throw new AuthException("会话无效或已过期，请重新登录");
        }
        return session;
    }

    public void remove(String token) {
        if (token != null) {
            sessions.remove(token);
        }
    }

    public int size() {
        return sessions.size();
    }

    public void clear() {
        sessions.clear();
    }
}
