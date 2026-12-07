package org.usf.inspect.server.config;

import static java.util.Collections.emptyList;
import static java.util.Objects.nonNull;
import static org.springframework.security.authentication.UsernamePasswordAuthenticationToken.authenticated;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;

import lombok.RequiredArgsConstructor;

/**
 * 
 * @author u$f
 *
 */
@RequiredArgsConstructor
public final class NamespaceAuthenticationCacheProvider implements AuthenticationProvider {

    private final JdbcTemplate template;
    private final PasswordEncoder passwordEncoder;
    
    private final Map<String, String> cache = new ConcurrentHashMap<>(); //TODO use Caffeine cache with TTL and max size

    @Override
    public boolean supports(Class<?> authentication) {
        return UsernamePasswordAuthenticationToken.class.isAssignableFrom(authentication);
    }

    @Override
    public Authentication authenticate(Authentication authentication) throws AuthenticationException {
        var nmsp = authentication.getName();
        if (nonNull(nmsp) && nmsp.matches("^[a-zA-Z0-9_-]{6,32}$")) {
    		var crdn = nonNull(authentication.getCredentials()) ? authentication.getCredentials().toString() : null;
            if(nonNull(crdn) && !crdn.isBlank()) {
                var expc = cache.computeIfAbsent(nmsp, this::lookupEncryptedToken);
                if(nonNull(expc) && passwordEncoder.matches(crdn, expc)) {
                	return authenticated(nmsp, null, emptyList());
                }
    		}
        }
        throw new BadCredentialsException("invalid authentication for namespace: " + nmsp);
    }

    String lookupEncryptedToken(String namespace) {
    	try {
    		return template.queryForObject("SELECT va_enc_tkn FROM e_nsp_ins WHERE va_nam=?",
    				(rs, idx)-> rs.getString("va_enc_tkn"), namespace);
    	}
        catch (EmptyResultDataAccessException e) {
            return null;
        }
    }
}
