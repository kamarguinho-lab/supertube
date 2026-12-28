import okhttp3.*;
import org.schabi.newpipe.extractor.*;
import org.schabi.newpipe.extractor.localization.*;
import org.schabi.newpipe.extractor.search.*;
import org.schabi.newpipe.extractor.stream.*;
import java.util.*;
import java.time.*;

public class T {
    static OkHttpClient c = new OkHttpClient();
    static class D extends org.schabi.newpipe.extractor.downloader.Downloader {
        public org.schabi.newpipe.extractor.downloader.Response execute(org.schabi.newpipe.extractor.downloader.Request r) throws java.io.IOException {
            RequestBody b = r.dataToSend() == null ? null : RequestBody.create(r.dataToSend());
            okhttp3.Request.Builder rb = new okhttp3.Request.Builder().method(r.httpMethod(), b).url(r.url())
                .addHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:140.0) Gecko/20100101 Firefox/140.0");
            for (Map.Entry<String, List<String>> e : r.headers().entrySet()) { rb.removeHeader(e.getKey()); for (String v : e.getValue()) rb.addHeader(e.getKey(), v); }
            try (okhttp3.Response res = c.newCall(rb.build()).execute()) {
                String body = res.body() == null ? null : res.body().string();
                return new org.schabi.newpipe.extractor.downloader.Response(res.code(), res.message(), res.headers().toMultimap(), body, res.request().url().toString());
            }
        }
    }
    public static void main(String[] a) throws Exception {
        NewPipe.init(new D(), new Localization("pt", "BR"), new ContentCountry("IE"));
        String[] qs = {"notícias Brasil hoje", "notícias futebol Brasil hoje", "notícias eleições Brasil hoje",
            "notícias política Brasil hoje", "Ireland news today", "Ireland football news today",
            "Ireland election news today", "notizie politica Italia oggi", "notícias previsão do tempo Brasil hoje",
            "notícias famosos Brasil hoje", "notícias mundo hoje"};
        StreamingService yt = ServiceList.YouTube;
        for (String q : qs) {
            try {
                SearchInfo i = SearchInfo.getInfo(yt, yt.getSearchQHFactory().fromQuery(q, Collections.singletonList("videos"), ""));
                int tot = 0, ok = 0; List<String> sample = new ArrayList<>();
                for (InfoItem it : i.getRelatedItems()) {
                    if (!(it instanceof StreamInfoItem)) continue;
                    StreamInfoItem s = (StreamInfoItem) it; tot++;
                    boolean old = false;
                    try { old = s.getUploadDate() != null && s.getUploadDate().offsetDateTime().isBefore(OffsetDateTime.now().minusDays(10)); } catch (Exception e) {}
                    boolean pass = !s.isShortFormContent() && !(s.getDuration() > 0 && s.getDuration() < 45) && !old;
                    if (pass) { ok++; if (sample.size() < 3) sample.add(s.getTextualUploadDate() + " | " + s.getName()); }
                }
                System.out.println("== " + q + " : " + ok + "/" + tot);
                for (String x : sample) System.out.println("   " + x);
            } catch (Exception e) { System.out.println("== " + q + " ERRO " + e); }
        }
    }
}
