package ch.scoutlab.ingest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Copie unique des donnees locales (H2) vers la base en ligne (PostgreSQL), pour ne pas
 * re-telecharger ce qui a deja coute du quota API. Lancement : profil "copy" (voir README).
 * <p>
 * Le schema cible est cree par Hibernate au demarrage ; les tables sont copiees dans l'ordre
 * des cles etrangeres (parents d'abord), puis les compteurs d'identifiants sont recales.
 */
@Component
@Profile("copy")
public class DataCopyRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataCopyRunner.class);
    private static final int BATCH = 500;

    private final DataSource target;
    private final ApplicationContext context;
    private final String sourceUrl;
    private final boolean overwrite;

    public DataCopyRunner(DataSource target, ApplicationContext context,
                          @Value("${scoutlab.copy.source-url:jdbc:h2:file:./data/scoutlab;AUTO_SERVER=TRUE}") String sourceUrl,
                          @Value("${scoutlab.copy.overwrite:false}") boolean overwrite) {
        this.target = target;
        this.context = context;
        this.sourceUrl = sourceUrl;
        this.overwrite = overwrite;
    }

    @Override
    public void run(String... args) throws Exception {
        int code = 0;
        try (Connection src = DriverManager.getConnection(sourceUrl, "sa", "");
             Connection dst = target.getConnection()) {
            dst.setAutoCommit(false);
            List<String> tables = orderedTables(dst);
            log.info("Tables a copier : {}", tables);

            if (!overwrite) {
                for (String t : tables) {
                    if (count(dst, t) > 0) {
                        throw new IllegalStateException("La table " + t + " n'est pas vide en ligne. "
                                + "Relancez avec --scoutlab.copy.overwrite=true pour la remplacer.");
                    }
                }
            }
            List<String> reversed = new ArrayList<>(tables);
            Collections.reverse(reversed);
            try (Statement st = dst.createStatement()) {
                for (String t : reversed) st.executeUpdate("delete from " + t);
            }
            for (String t : tables) {
                long n = copy(src, dst, t);
                log.info("  {} : {} lignes", t, n);
            }
            resetIdentities(dst, tables);
            dst.commit();
            log.info("Copie terminee.");
        } catch (Exception e) {
            log.error("Copie interrompue (rien n'a ete enregistre en ligne) : {}", e.getMessage());
            code = 1;
        }
        int exit = code;
        System.exit(SpringApplication.exit(context, () -> exit));
    }

    /** Tables de la base cible, parents avant enfants. */
    private static List<String> orderedTables(Connection dst) throws SQLException {
        DatabaseMetaData md = dst.getMetaData();
        Map<String, Set<String>> parents = new LinkedHashMap<>();
        try (ResultSet rs = md.getTables(null, "public", "%", new String[]{"TABLE"})) {
            while (rs.next()) parents.put(rs.getString("TABLE_NAME"), new LinkedHashSet<>());
        }
        for (String t : parents.keySet()) {
            try (ResultSet rs = md.getImportedKeys(null, "public", t)) {
                while (rs.next()) {
                    String parent = rs.getString("PKTABLE_NAME");
                    if (!parent.equals(t)) parents.get(t).add(parent);
                }
            }
        }
        List<String> ordered = new ArrayList<>();
        while (ordered.size() < parents.size()) {
            boolean progress = false;
            for (var e : parents.entrySet()) {
                if (!ordered.contains(e.getKey()) && ordered.containsAll(e.getValue())) {
                    ordered.add(e.getKey());
                    progress = true;
                }
            }
            if (!progress) throw new IllegalStateException("Dependances circulaires entre tables");
        }
        return ordered;
    }

    private static long count(Connection c, String table) throws SQLException {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("select count(*) from " + table)) {
            rs.next();
            return rs.getLong(1);
        }
    }

    private static long copy(Connection src, Connection dst, String table) throws SQLException {
        List<String> columns = new ArrayList<>();
        try (ResultSet rs = dst.getMetaData().getColumns(null, "public", table, "%")) {
            while (rs.next()) columns.add(rs.getString("COLUMN_NAME"));
        }
        String cols = String.join(", ", columns);
        String marks = String.join(", ", Collections.nCopies(columns.size(), "?"));
        long n = 0;
        try (Statement read = src.createStatement();
             ResultSet rs = read.executeQuery("select " + cols + " from " + table);
             PreparedStatement write = dst.prepareStatement(
                     "insert into " + table + " (" + cols + ") overriding system value values (" + marks + ")")) {
            while (rs.next()) {
                for (int i = 1; i <= columns.size(); i++) write.setObject(i, rs.getObject(i));
                write.addBatch();
                if (++n % BATCH == 0) write.executeBatch();
            }
            write.executeBatch();
        }
        return n;
    }

    /** Apres insertion d'identifiants explicites, les prochains identifiants generes doivent suivre. */
    private static void resetIdentities(Connection dst, List<String> tables) throws SQLException {
        for (String t : tables) {
            try (ResultSet cols = dst.getMetaData().getColumns(null, "public", t, "id")) {
                if (!cols.next()) continue; // table sans colonne id (ex. app_setting)
            }
            try (Statement st = dst.createStatement();
                 ResultSet rs = st.executeQuery("select pg_get_serial_sequence('" + t + "', 'id')")) {
                if (!rs.next() || rs.getString(1) == null) continue;
                String seq = rs.getString(1);
                try (Statement up = dst.createStatement()) {
                    up.execute("select setval('" + seq + "', coalesce((select max(id) from " + t + "), 0) + 1, false)");
                }
            }
        }
    }
}
