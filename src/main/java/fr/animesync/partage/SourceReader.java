package fr.animesync.partage;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.TimeUnit;
import okhttp3.*;

/** One bounded page read per explicit selection, no cookies or JavaScript runtime. */
final class SourceReader {
    private static final int MAX_BYTES=2*1024*1024;

    static boolean external(InetAddress address) {
        if(address.isAnyLocalAddress() || address.isSiteLocalAddress() || address.isLinkLocalAddress() ||
            address.isLoopbackAddress() || address.isMulticastAddress())return false;
        byte[] bytes=address.getAddress();
        if(bytes.length==16)return (bytes[0]&0xe0)==0x20;
        int a=bytes[0]&255,b=bytes[1]&255;
        return a>0 && a<224 && !(a==100 && b>=64 && b<=127) && !(a==198 && (b==18 || b==19));
    }

    // Shared by discovery and playback, including nested HLS/DASH requests.
    static final OkHttpClient HTTP=new OkHttpClient.Builder()
        .connectTimeout(7,TimeUnit.SECONDS).readTimeout(12,TimeUnit.SECONDS)
        .followSslRedirects(false)
        .dns(host->{
            List<InetAddress> addresses=Dns.SYSTEM.lookup(host);
            for(InetAddress address:addresses)if(!external(address))throw new UnknownHostException();
            return addresses;
        })
        .addInterceptor(chain->{
            if(VideoLinks.safe(chain.request().url().toString()).isEmpty())throw new IOException();
            return chain.proceed(chain.request());
        })
        .addNetworkInterceptor(chain->{
            Response response=chain.proceed(chain.request());
            if(response.isRedirect()) {
                HttpUrl next=response.request().url().resolve(response.header("Location",""));
                if(next==null || VideoLinks.safe(next.toString()).isEmpty()) {
                    response.close();
                    throw new IOException();
                }
            }
            return response;
        }).build();

    static final String AGENT="Anime-SYNC-Atelier/2.3 (Android)";

    private static Call page(OkHttpClient client,String url,int seconds) throws IOException {
        String safe=VideoLinks.safe(url);
        if(safe.isEmpty())throw new IOException("Invalid address");
        Request request=new Request.Builder().url(safe).header("User-Agent",AGENT).build();
        Call call=client.newCall(request);
        call.timeout().timeout(seconds,TimeUnit.SECONDS);
        return call;
    }

    static Call reader(OkHttpClient client,String url) throws IOException {
        return page(client,url,8);
    }

    static List<VideoLinks.Link> media(Response response,int episode) throws IOException {
        if(!response.isSuccessful() || response.body()==null)return Collections.emptyList();
        String url=response.request().url().toString();
        String type=response.header("Content-Type","").toLowerCase(Locale.ROOT);
        if(!VideoLinks.format(url,type).isEmpty())return ReaderMedia.parse(url,type,"",episode);
        if(!type.isEmpty() && !type.contains("html") && !type.startsWith("text/") &&
                !type.contains("json"))return Collections.emptyList();
        return ReaderMedia.parse(url,type,body(response),episode);
    }

    private static VideoLinks direct(String url,String kind) {
        VideoLinks result=new VideoLinks();
        result.add(new VideoLinks.Link(url,kind,""));
        return result;
    }

    static VideoLinks discover(OkHttpClient client,String url,int episode) throws IOException {
        if(VideoLinks.safe(url).isEmpty())throw new IOException();
        String kind=VideoLinks.format(url,"");
        if(!kind.isEmpty())return direct(url,kind);
        VideoLinks result;
        String base;
        try(Response r=get(client,url)) {
            base=r.request().url().toString();
            VoiranimePage.Route requested=VoiranimePage.route(url);
            if(requested!=null) {
                VoiranimePage.Route landed=VoiranimePage.route(base);
                if(!requested.sameEpisode(landed) || !requested.language.equals(landed.language))
                    throw new IOException("Unexpected episode redirect");
            }
            String type=r.header("Content-Type","").toLowerCase(Locale.ROOT);
            String video=VideoLinks.format(base,type);
            if(!video.isEmpty())return direct(base,video);
            if(!type.isEmpty() && !type.contains("html") && !type.startsWith("text/") &&
                !type.contains("json"))return new VideoLinks();
            String html=body(r);
            if(type.contains("json")) {
                result=new VideoLinks();
                result.sources(base,html,episode);
            } else result=VideoLinks.parse(base,html,episode);
        }
        if(!result.indexUrl.isEmpty()) {
            try(Response index=get(client,result.indexUrl)) {
                if(index.request().url().host().equalsIgnoreCase(URI.create(base).getHost()))
                    result.episodeLists(base,body(index),episode);
            } catch(IOException ignored) { /* Keep independent sources from the original page. */ }
        }
        return result;
    }

    private static Response get(OkHttpClient client,String url) throws IOException {
        Response response=page(client,url,15).execute();
        if(response.isSuccessful() && response.body()!=null)return response;
        response.close();
        throw new IOException();
    }

    private static String body(Response response) throws IOException {
        ResponseBody body=response.body();
        if(body.contentLength()>MAX_BYTES || body.source().request(MAX_BYTES+1L))throw new IOException();
        return new String(body.bytes(),StandardCharsets.UTF_8);
    }
}
