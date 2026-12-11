package org.usf.inspect.server.dao;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Repository
@RequiredArgsConstructor
public class AdminDao {
	
    private final JdbcTemplate template;

    public boolean saveNamespace(String namespace, String encryptedToken) {
    	try {
    		return template.update("INSERT INTO e_nsp_ins(va_nam, va_enc_tkn) VALUES(?, ?)", namespace, encryptedToken) == 1;
    	}
    	catch (DataIntegrityViolationException e) {
    		log.error("Failed to save namespace: " + namespace, e);
    	}
    	return false;
    }
}
