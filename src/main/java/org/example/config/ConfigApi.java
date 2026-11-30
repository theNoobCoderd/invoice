package org.example.config;

public final class ConfigApi {
    private ConfigApi() {}
    public record Config(String supabaseUrl, String supabasePublishableKey) {
        public Config {
            boolean publicKey = supabasePublishableKey.startsWith("sb_publishable_");
            if (!publicKey) {
                try {
                    publicKey = "anon".equals(com.nimbusds.jwt.SignedJWT.parse(supabasePublishableKey)
                            .getJWTClaimsSet().getStringClaim("role"));
                } catch (java.text.ParseException ex) {
                    throw new IllegalArgumentException("SUPABASE_PUBLISHABLE_KEY must be a publishable or legacy anon key.");
                }
            }
            if (!publicKey) {
                throw new IllegalArgumentException("SUPABASE_PUBLISHABLE_KEY must not contain a secret or service-role key.");
            }
        }
    }
}
