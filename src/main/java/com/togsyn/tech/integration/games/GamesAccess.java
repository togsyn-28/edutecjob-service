package com.togsyn.tech.integration.games;

import com.togsyn.tech.repo.UserDetailsRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;

final class GamesAccess {
    private GamesAccess() {}

    static String subject(Jwt jwt) {
        if (jwt == null || jwt.getSubject() == null || jwt.getSubject().isBlank() || jwt.getSubject().length() > 128)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return jwt.getSubject();
    }

    static void admin(UserDetailsRepository users, Jwt jwt) {
        var user = users.findByUserId(subject(jwt));
        if (user == null || !Boolean.TRUE.equals(user.getActive()) || !users.isAdmin(user.getId()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    }
}
