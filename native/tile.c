// SPDX-License-Identifier: LGPL-2.1-or-later
// One independent HEIF tile. No file or network access in the native decoder.
#include <jni.h>
#include <libavcodec/avcodec.h>
#include <libavutil/pixdesc.h>

static int sample(const AVFrame *f, int p, int x, int y, int depth) {
    const uint8_t *row = f->data[p] + (ptrdiff_t)y*f->linesize[p];
    return depth == 8 ? row[x] : ((const uint16_t*)row)[x] >> (depth-8);
}

JNIEXPORT jintArray JNICALL Java_app_daylight_TileCodec_decodeInto(
    JNIEnv *env, jobject self, jbyteArray header, jbyteArray data, jint n, jint width, jint height, jintArray pixels) {
    const AVCodec *codec = avcodec_find_decoder(AV_CODEC_ID_HEVC);
    AVCodecContext *ctx = avcodec_alloc_context3(codec);
    AVPacket *pkt = av_packet_alloc();
    AVFrame *frame = av_frame_alloc();
    jintArray result = NULL;
    int hn = (*env)->GetArrayLength(env,header);
    if (!codec || !ctx || !pkt || !frame || hn < 23 || hn > 65536 || n < 1 ||
        n > (*env)->GetArrayLength(env,data) || n > 16777216 || width < 1 || height < 1 || width > 4096 || height > 4096 ||
        width*height > 4194304 || (*env)->GetArrayLength(env,pixels)!=width*height) goto done;
    ctx->thread_count = 1;
    ctx->max_pixels = 4600000;
    ctx->err_recognition = AV_EF_EXPLODE;
    ctx->extradata = av_mallocz(hn + AV_INPUT_BUFFER_PADDING_SIZE);
    if (!ctx->extradata || av_new_packet(pkt,n) < 0) goto done;
    ctx->extradata_size = hn;
    (*env)->GetByteArrayRegion(env,header,0,hn,(jbyte*)ctx->extradata);
    (*env)->GetByteArrayRegion(env,data,0,n,(jbyte*)pkt->data);
    if (avcodec_open2(ctx,codec,NULL)<0 || avcodec_send_packet(ctx,pkt)<0) goto done;
    avcodec_send_packet(ctx,NULL);
    if (avcodec_receive_frame(ctx,frame)<0 || frame->decode_error_flags ||
        frame->width!=width || frame->height!=height) goto done;
    const AVPixFmtDescriptor *fmt = av_pix_fmt_desc_get(frame->format);
    if (!fmt || fmt->nb_components != 3 || !(fmt->flags & AV_PIX_FMT_FLAG_PLANAR) ||
        (fmt->flags & (AV_PIX_FMT_FLAG_RGB|AV_PIX_FMT_FLAG_BE)) ||
        fmt->comp[2].plane!=2 || !frame->data[0] || !frame->data[1] || !frame->data[2]) goto done;
    int depth = fmt->comp[0].depth;
    if (depth!=8 && depth!=10 && depth!=12) goto done;
    int full = frame->color_range == AVCOL_RANGE_JPEG;
    int hd = frame->colorspace == AVCOL_SPC_BT709;
    result = pixels;
    jint row[4096];
    for (int y=0;y<height;y++) {
        for (int x=0;x<width;x++) {
            int u=x>>fmt->log2_chroma_w, v=y>>fmt->log2_chroma_h;
            int l=sample(frame,0,x,y,depth);
            int cb=sample(frame,1,u,v,depth)-128, cr=sample(frame,2,u,v,depth)-128;
            int t=(full ? 256*l : 298*(l-16))+128;
            int r=t+(hd?(full?403:459):(full?359:409))*cr;
            int g=t-(hd?(full?48:55):(full?88:100))*cb-(hd?(full?120:136):(full?183:208))*cr;
            int b=t+(hd?(full?475:541):(full?454:516))*cb;
            row[x]=0xff000000u | (av_clip_uint8(r>>8)<<16) | (av_clip_uint8(g>>8)<<8) | av_clip_uint8(b>>8);
        }
        (*env)->SetIntArrayRegion(env,result,y*width,width,row);
    }
done:
    av_frame_free(&frame);
    av_packet_free(&pkt);
    avcodec_free_context(&ctx);
    return result;
}
