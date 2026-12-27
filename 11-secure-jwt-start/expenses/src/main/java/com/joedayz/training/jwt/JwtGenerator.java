package com.joedayz.training.jwt;

import io.smallrye.jwt.build.Jwt;

public class JwtGenerator {

    private static final String ISSUER = "https://example.com/joedayztraining";

    // TODO: Agregar los claims "sub", "aud" y "locale", y el grupo USER
    public static String generateJwtForRegularUser( String username ) {
        return Jwt.issuer( ISSUER )
                .upn( username + "@example.com" )
                .sign();
    }

    // TODO: Agregar los claims "sub" y "locale", y los grupos USER y ADMIN
    public static String generateJwtForAdmin( String username ) {
        return Jwt.issuer( ISSUER )
                .upn( username + "@example.com" )
                .sign();
    }
}
