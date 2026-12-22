package edu.cjsy.labres.service.impl;

import edu.cjsy.labres.dao.DaoFactory;
import edu.cjsy.labres.dao.TransactionManager;
import edu.cjsy.labres.domain.User;
import edu.cjsy.labres.exception.AuthException;
import edu.cjsy.labres.service.AuthService;
import edu.cjsy.labres.util.PasswordUtil;

/** 登录认证实现：按用户名查询并校验 PBKDF2 哈希，失败信息不区分“用户不存在”和“密码错误”。 */
public class AuthServiceImpl implements AuthService {

    private final TransactionManager txManager;

    public AuthServiceImpl(TransactionManager txManager) {
        this.txManager = txManager;
    }

    @Override
    public User login(String username, String password) {
        if (username == null || username.isBlank() || password == null || password.isEmpty()) {
            throw new AuthException("用户名和密码不能为空");
        }
        User user = txManager.execute(conn ->
                        new DaoFactory(conn).userDao().findByUsername(username.trim()))
                .orElseThrow(() -> new AuthException("用户名或密码错误"));
        if (!PasswordUtil.verify(password, user.getPasswordHash())) {
            throw new AuthException("用户名或密码错误");
        }
        return user;
    }
}
