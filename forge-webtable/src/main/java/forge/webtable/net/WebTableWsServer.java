package forge.webtable.net;

import java.util.LinkedHashMap;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import forge.webtable.WebTableSession;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelPipeline;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.HttpServerCodec;
import io.netty.handler.codec.http.QueryStringDecoder;
import io.netty.handler.codec.http.websocketx.TextWebSocketFrame;
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolHandler;
import io.netty.util.AttributeKey;

/**
 * Netty WebSocket endpoint on a dedicated port (HTTP UI stays on JDK HttpServer).
 * Clients connect with {@code ?seat=<token>} and receive authoritative state JSON.
 */
public final class WebTableWsServer {
    private static final AttributeKey<String> SEAT = AttributeKey.valueOf("seatToken");
    private static final AttributeKey<java.util.function.Consumer<Map<String, Object>>> CLIENT =
            AttributeKey.valueOf("seatClient");

    private final int port;
    private final WebTableSession session;
    private final Gson gson = new Gson();
    private EventLoopGroup boss;
    private EventLoopGroup worker;
    private Channel serverChannel;

    public WebTableWsServer(final int port, final WebTableSession session) {
        this.port = port;
        this.session = session;
    }

    public void start() throws InterruptedException {
        boss = new NioEventLoopGroup(1);
        worker = new NioEventLoopGroup();
        final ServerBootstrap b = new ServerBootstrap();
        b.group(boss, worker)
                .channel(NioServerSocketChannel.class)
                .childHandler(new ChannelInitializer<SocketChannel>() {
                    @Override
                    protected void initChannel(final SocketChannel ch) {
                        final ChannelPipeline p = ch.pipeline();
                        p.addLast(new HttpServerCodec());
                        p.addLast(new HttpObjectAggregator(65536));
                        p.addLast(new WebSocketServerProtocolHandler("/ws", null, true, 65536, false, true) /* checkStartsWith: client URL is /ws?seat=<token> */);
                        p.addLast(new SeatHandler());
                    }
                });
        serverChannel = b.bind(port).sync().channel();
    }

    public void stop() {
        if (serverChannel != null) {
            serverChannel.close();
        }
        if (boss != null) {
            boss.shutdownGracefully();
        }
        if (worker != null) {
            worker.shutdownGracefully();
        }
    }

    private final class SeatHandler extends SimpleChannelInboundHandler<Object> {
        @Override
        public void userEventTriggered(final ChannelHandlerContext ctx, final Object evt) throws Exception {
            if (evt instanceof WebSocketServerProtocolHandler.HandshakeComplete complete) {
                final QueryStringDecoder decoder = new QueryStringDecoder(complete.requestUri());
                String seatToken = null;
                if (decoder.parameters().containsKey("seat") && !decoder.parameters().get("seat").isEmpty()) {
                    seatToken = decoder.parameters().get("seat").get(0);
                }
                final WebTableSession.Seat seat = seatToken == null
                        ? session.getHumanSeat() : session.getSeat(seatToken);
                if (seat == null) {
                    ctx.writeAndFlush(new TextWebSocketFrame(gson.toJson(Map.of(
                            "type", "error",
                            "error", "No seat. Start a match from the lobby first."))));
                    return;
                }
                ctx.channel().attr(SEAT).set(seat.token);
                final Channel ch = ctx.channel();
                final java.util.function.Consumer<Map<String, Object>> client = msg -> {
                    if (ch.isActive()) {
                        ch.writeAndFlush(new TextWebSocketFrame(gson.toJson(msg)));
                    }
                };
                ctx.channel().attr(CLIENT).set(client);
                seat.addClient(client);
                final Map<String, Object> hello = new LinkedHashMap<>();
                hello.put("type", "hello");
                hello.put("seatToken", seat.token);
                hello.put("matchStarted", session.isMatchStarted());
                ch.writeAndFlush(new TextWebSocketFrame(gson.toJson(hello)));
                session.resync(seat);
            }
            super.userEventTriggered(ctx, evt);
        }

        @Override
        protected void channelRead0(final ChannelHandlerContext ctx, final Object msg) {
            if (!(msg instanceof TextWebSocketFrame text)) {
                return;
            }
            final String seatToken = ctx.channel().attr(SEAT).get();
            if (seatToken == null) {
                return;
            }
            try {
                final JsonObject json = JsonParser.parseString(text.text()).getAsJsonObject();
                if (!json.has("seatToken")) {
                    json.addProperty("seatToken", seatToken);
                }
                session.handleClientMessage(seatToken, json);
            } catch (final Exception e) {
                final String err = e.getMessage() == null ? e.toString() : e.getMessage();
                ctx.writeAndFlush(new TextWebSocketFrame(gson.toJson(Map.of(
                        "type", "error", "error", err))));
            }
        }

        @Override
        public void channelInactive(final ChannelHandlerContext ctx) {
            final String seatToken = ctx.channel().attr(SEAT).get();
            final java.util.function.Consumer<Map<String, Object>> client = ctx.channel().attr(CLIENT).get();
            final WebTableSession.Seat seat = session.getSeat(seatToken);
            if (seat != null && client != null) {
                seat.removeClient(client);
            }
        }

        @Override
        public void exceptionCaught(final ChannelHandlerContext ctx, final Throwable cause) {
            cause.printStackTrace();
            ctx.close();
        }
    }
}
