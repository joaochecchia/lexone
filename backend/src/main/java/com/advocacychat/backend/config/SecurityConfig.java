    package com.advocacychat.backend.config;

    import lombok.RequiredArgsConstructor;
    import org.springframework.context.annotation.Bean;
    import org.springframework.context.annotation.Configuration;
    import org.springframework.http.HttpMethod;
    import org.springframework.security.authentication.AuthenticationManager;
    import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
    import org.springframework.security.config.annotation.web.builders.HttpSecurity;
    import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
    import org.springframework.security.config.http.SessionCreationPolicy;
    import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
    import org.springframework.security.crypto.password.PasswordEncoder;
    import org.springframework.security.web.SecurityFilterChain;
    import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
    import org.springframework.web.cors.CorsConfiguration;
    import org.springframework.web.cors.CorsConfigurationSource;
    import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

    @Configuration
    @EnableWebSecurity
    @RequiredArgsConstructor
    public class SecurityConfig {

        private final SecurityFilter securityFilter;

        @Bean
        public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
            return http
                    .csrf(csfr -> csfr.disable())
                    .cors(cors -> {})
                    .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                    .authorizeHttpRequests(authorize -> authorize
                            .requestMatchers(HttpMethod.POST, "/auth/register").permitAll()
                            .requestMatchers(HttpMethod.POST, "/auth/login").permitAll()
                            .requestMatchers(HttpMethod.GET, "/auth/me").permitAll()
                            .requestMatchers(HttpMethod.POST, "/auth/logout").permitAll()
                            .requestMatchers(HttpMethod.POST, "/pagamento/pix").permitAll()
                            .requestMatchers(HttpMethod.POST, "/pagamento/cartao").permitAll()
                            .requestMatchers(HttpMethod.POST, "/pagamento/debito").permitAll()
                            .requestMatchers(HttpMethod.GET, "/pagamento/status/**").permitAll()
                            .requestMatchers(HttpMethod.POST, "/pagamento/webhook").permitAll()
                            .requestMatchers(HttpMethod.GET, "/cadastro/verificar").permitAll()
                            .requestMatchers(HttpMethod.POST, "/auth/2fa/enviar").permitAll()
                            .requestMatchers(HttpMethod.POST, "/auth/2fa/verificar").permitAll()
                            .requestMatchers("/build-chat/**").permitAll()
                            .requestMatchers("/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**").permitAll()
                            .requestMatchers("/admin/**").hasRole("ADMIN")
                            .requestMatchers("/escritorio/**").hasRole("ADMIN")
                            .requestMatchers(HttpMethod.GET, "/dono/getAll").hasRole("ADMIN")
                            .requestMatchers(HttpMethod.POST, "/dono").hasRole("ADMIN")
                            .requestMatchers(HttpMethod.DELETE, "/dono/**").hasRole("ADMIN")
                            .requestMatchers("/dono/**").hasAnyRole("DONO", "ADMIN")
                            .requestMatchers(HttpMethod.POST, "/advogado").hasAnyRole("DONO", "ADMIN")
                            .requestMatchers(HttpMethod.DELETE, "/advogado/**").hasAnyRole("DONO", "ADMIN")
                            .requestMatchers("/advogado/**").hasAnyRole("ADVOGADO", "DONO", "ADMIN")
                            .requestMatchers(HttpMethod.POST, "/cliente").hasAnyRole("DONO", "ADMIN")
                            .requestMatchers(HttpMethod.DELETE, "/cliente/**").hasAnyRole("DONO", "ADMIN")
                            .requestMatchers("/cliente/**").hasAnyRole("CLIENTE", "ADVOGADO", "DONO", "ADMIN")
                            .anyRequest().authenticated()
                    )
                    .addFilterBefore(securityFilter, UsernamePasswordAuthenticationFilter.class)
                    .build();
        }

        @Bean
        public CorsConfigurationSource corsConfigurationSource() {
            CorsConfiguration configuration = new CorsConfiguration();

            configuration.addAllowedOriginPattern("*");
            configuration.addAllowedHeader("*");
            configuration.addAllowedMethod("*");
            configuration.addAllowedHeader("Authorization");
            configuration.addExposedHeader("Authorization");
            configuration.setAllowCredentials(true);

            UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
            source.registerCorsConfiguration("/**", configuration);

            return source;
        }

        @Bean
        public AuthenticationManager authenticationManager(AuthenticationConfiguration authenticationConfiguration) throws Exception {
            return authenticationConfiguration.getAuthenticationManager();
        }

        @Bean
        public PasswordEncoder passwordEncoder() {
            return new BCryptPasswordEncoder();
        }
    }
