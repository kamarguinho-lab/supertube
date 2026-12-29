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
        StreamingService yt = ServiceList.YouTube;
        try {
            org.schabi.newpipe.extractor.kiosk.KioskInfo k = org.schabi.newpipe.extractor.kiosk.KioskInfo.getInfo(yt, yt.getKioskList().getListLinkHandlerFactoryByType("live").fromId("live").getUrl());
            int live = 0; for (InfoItem it : k.getRelatedItems()) if (it instanceof StreamInfoItem && ((StreamInfoItem) it).getStreamType() == StreamType.LIVE_STREAM) live++;
            System.out.println("== kiosk live " + live + "/" + k.getRelatedItems().size());
        } catch (Exception e) { System.out.println("== kiosk ERRO " + e); }
        String[] qs = {"notícias ao vivo agora", "CNN Brasil ao vivo", "live news now", "Sky News live", "RTÉ News live",
            "noticias en vivo Argentina", "noticias en vivo México", "noticias en vivo Venezuela", "noticias en vivo Colombia",
            "SIC Notícias em direto", "noticias en directo España", "world news live", "notizie in diretta", "Nachrichten live", "info en direct"};
        for (String q : qs) {
            try {
                SearchInfo i = SearchInfo.getInfo(yt, yt.getSearchQHFactory().fromQuery(q, Collections.singletonList("videos"), ""));
                int tot = 0, live = 0; List<String> sample = new ArrayList<>();
                for (InfoItem it : i.getRelatedItems()) {
                    if (!(it instanceof StreamInfoItem)) continue;
                    StreamInfoItem s = (StreamInfoItem) it; tot++;
                    if (s.getStreamType() == StreamType.LIVE_STREAM) { live++; if (sample.size() < 4) sample.add(s.getUploaderName() + " | " + s.getName()); }
                }
                System.out.println("== " + q + " : live " + live + "/" + tot);
                for (String x : sample) System.out.println("   " + x);
            } catch (Exception e) { System.out.println("== " + q + " ERRO " + e); }
        }
    }
}
