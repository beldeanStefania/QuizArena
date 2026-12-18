package com.quizarena.platform;

import java.security.Principal;
import java.util.Set;

public record ApiUser(String name, Set<String> roles) implements Principal {
    @Override
    public String getName() {
        return name;
    }
}
