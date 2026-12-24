package dev.keisuzuki.taskreflow;

import static org.mockito.BDDMockito.given;

import dev.keisuzuki.taskreflow.web.AppClock;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * API のテストに共通の土台．アプリ全体を起動し，HTTP の要求から DB までを通して確かめる．
 * テスト専用の DB に繋ぐ設定と，表を空にする処理を，このクラスにまとめて置く．
 * 別々に置くと，設定を付け忘れたテストが開発用の DB を空にしてしまうため．
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class ApiTestBase {

    /**
     * テストの中での「今日」．2026-06-03 は水曜．
     * 本物の日付を使うと，実行する日によって「今日より前か後か」が変わり，結果が変わる．
     */
    protected static final LocalDate TODAY = LocalDate.of(2026, 6, 3);

    /** サーバーを立てずに，HTTP の要求を Controller まで届ける道具． */
    @Autowired
    protected MockMvc mockMvc;

    /** テストの準備（行を直接入れる）と，結果の確認（行を直接読む）に使う． */
    @Autowired
    protected JdbcClient jdbcClient;

    /** 本物の AppClock の代わりに置く偽物．アプリの中で「今日」を聞かれると，TODAY を答える． */
    @MockitoBean
    protected AppClock appClock;

    @Value("${spring.datasource.url}")
    private String datasourceUrl;

    /** 偽物の答えはテストごとに消えるので，毎回教え直す． */
    @BeforeEach
    void fixToday() {
        given(appClock.today()).willReturn(TODAY);
    }

    /**
     * 各テストの前に表を空にし，テストが互いの残した行に影響されないようにする．
     * users は消さない．data.sql が入れた開発用ユーザー（id = 1）を全テストが使うため．
     */
    @BeforeEach
    void clearTables() {
        // 環境変数 SPRING_DATASOURCE_URL は設定ファイルより優先される．
        // 設定されたままテストを走らせても，テスト用でない DB は空にしない
        if (!datasourceUrl.endsWith("/taskreflow_test")) {
            throw new IllegalStateException("テスト用でない DB に繋がっています：" + datasourceUrl);
        }
        jdbcClient.sql("""
                TRUNCATE fixed_events, recurring_events, user_work_hours, tasks
                RESTART IDENTITY
                """)
                .update();
    }
}
