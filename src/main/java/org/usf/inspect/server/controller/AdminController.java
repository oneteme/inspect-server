package org.usf.inspect.server.controller;

import static java.util.Objects.nonNull;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;
import static org.springframework.http.ResponseEntity.badRequest;
import static org.springframework.http.ResponseEntity.internalServerError;
import static org.springframework.http.ResponseEntity.ok;
import static org.springframework.http.ResponseEntity.status;

import java.util.Map;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.usf.inspect.server.dao.AdminDao;
import org.usf.inspect.server.dto.NamespaceDto;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@CrossOrigin()
@ConditionalOnProperty(name = "spring.security.enabled", havingValue = "true")
@RequestMapping(value = "/admin", produces = APPLICATION_JSON_VALUE) //TODO rename to api/v1/manage
@RequiredArgsConstructor
public class AdminController {
	
	 private final AdminDao dao;
	 private final PasswordEncoder passwordEncoder;

    @PostMapping("namespace/{namespace:[\\w\\-]+}") //TODO no need to post an object, just a password string in the body
    public ResponseEntity<Object> addNamespace(@PathVariable String namespace, @RequestBody NamespaceDto nsp) {
        if(nonNull(nsp) && nonNull(nsp.password()) && !nsp.password().isBlank()) { 
    		try {
            	return dao.saveNamespace(namespace, passwordEncoder.encode(nsp.password()))
            			? ok().body(true) //TODO return namespace as  ResponseEntity<String> 
            			: status(CONFLICT).body(Map.of(  //TODO return message as  ResponseEntity<String> 
            					"error", "NAMESPACE_INVALID",
                    			"message", "Namespace invalide: " + namespace));
    		}
    		catch (Exception e) {
				return internalServerError().body(Map.of(  //TODO return namespace as  ResponseEntity<String> 
						"error", "internal_error",
						"message", "Internal server error: " + e.getMessage()));
			}
		}
		return badRequest().body(Map.of( //TODO return namespace as  ResponseEntity<String> 
				"error", "invalid_request",
				"message", "bad request: namespace or password is invalid"));
    }
}
