package de.fuersorgebuch.shared.internal;

import de.fuersorgebuch.shared.SecretBox;
import java.time.Clock;
import java.util.Base64;
import javax.sql.DataSource;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

@Configuration
class SharedConfig {

    @ConfigurationProperties("fsb.crypto")
    record CryptoProperties(String masterKey) {
    }

    @Bean
    PlatformTransactionManager transactionManager(DataSource dataSource) {
        return new RlsTransactionManager(dataSource);
    }

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    SecretBox secretBox(CryptoProperties props) {
        if (props.masterKey() == null || props.masterKey().isBlank()) {
            throw new IllegalStateException("fsb.crypto.master-key fehlt (Base64, 32 Byte)");
        }
        return new SecretBox(Base64.getDecoder().decode(props.masterKey()));
    }
}
