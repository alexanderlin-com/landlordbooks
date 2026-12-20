package com.alexanderlin.landlordbooks.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param dataDir folder that holds the database; blank means the OS app-data folder
 * @param dbFile  database file name inside {@code dataDir}
 */
@ConfigurationProperties("landlordbooks")
public record AppProperties(String dataDir, @DefaultValue("landlordbooks.db") String dbFile) {
}
