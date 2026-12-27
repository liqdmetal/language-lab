// Standalone, CPU-only llama.cpp classifier. No server or command interpreter.
#include "llama.h"
#include <cstdio>
#include <cstring>
#include <string>
#include <vector>

int main(int argc, char **argv) {
    const bool reads = argc == 3 && std::strcmp(argv[2], "reads") == 0;
    if (argc != 2 && !reads) return 1;
    char input[100];
    if (!fgets(input, sizeof(input), stdin)) return 1;
    std::string request(input);
    if (request.empty() || request.size() > 96 ||
        request.find_first_not_of("abcdefghijklmnopqrstuvwxyz ") != std::string::npos) return 1;
    std::string prompt = reads ?
        "<|im_start|>user\nClassify the operation requested, even if data is missing. Output ONE label only.\n"
        "WORD: word count, word tally, number of words in writing\n"
        "DAY: weekday count or weekday tally for a date interval\n"
        "COST: category totals or category breakdown of purchases or bills\n"
        "NONE: other operations\nRequest: "
        + request + "<|im_end|>\n<|im_start|>assistant\n<think></think>" :
        "<|im_start|>user\nChoose ONE label for a spreadsheet. SUM means combine or add up money, bills or prices. "
        "MEAN means typical or average. MAX means biggest or highest. NONE otherwise. Output label only. Request: "
        + request + "<|im_end|>\n<|im_start|>assistant\n<think></think>";
    llama_backend_init();
    llama_model_kv_override override_kv[2]{};
    strcpy(override_kv[0].key, "dory2.num_loops");
    override_kv[0].tag = LLAMA_KV_OVERRIDE_TYPE_INT;
    override_kv[0].val_i64 = 1;
    auto mp = llama_model_default_params();
    mp.n_gpu_layers = 0;
    mp.kv_overrides = override_kv;
    auto *model = llama_model_load_from_file(argv[1], mp);
    if (!model) return 2;
    auto *vocab = llama_model_get_vocab(model);
    llama_token tokens[256];
    int n = llama_tokenize(vocab, prompt.data(), prompt.size(), tokens, 256, true, true);
    if (n <= 0) return 3;
    auto cp = llama_context_default_params();
    cp.n_threads = cp.n_threads_batch = 4;
    cp.n_ctx = 512;
    cp.n_batch = 256;
    cp.n_ubatch = 32;
    auto *ctx = llama_init_from_model(model, cp);
    if (!ctx) return 4;
    auto *batch = llama_batch_ext_init(ctx);
    auto *sampler = llama_sampler_chain_init(llama_sampler_chain_default_params());
    auto *grammar = llama_sampler_init_grammar(vocab,reads ?
        "root ::= \"WORD\" | \"DAY\" | \"COST\" | \"NONE\"" :
        "root ::= \"SUM\" | \"MEAN\" | \"MAX\" | \"NONE\"", "root");
    if (!grammar || !sampler || !batch) return 5;
    llama_sampler_chain_add(sampler, grammar);
    llama_sampler_chain_add(sampler, llama_sampler_init_greedy());
    std::string output;
    int pos = 0;
    for (int step = 0; step < 8; ++step) {
        llama_batch_ext_clear(batch);
        for (int i = 0; i < n; ++i) {
            auto idx = llama_batch_ext_add_token(batch, 0, tokens[i]);
            llama_batch_ext_set_pos(batch, idx, &pos);
            ++pos;
            if (i == n - 1) llama_batch_ext_set_output_logits(batch, idx, true);
        }
        if (llama_process(ctx, LLAMA_PROCESS_TYPE_DECODE, batch)) return 6;
        auto next = llama_sampler_sample(sampler,ctx,-1);
        if (llama_vocab_is_eog(vocab,next)) {
            if (output!="NONE" && (reads ? output!="WORD" && output!="DAY" && output!="COST"
                                         : output!="SUM" && output!="MEAN" && output!="MAX")) return 7;
            puts(output.c_str());
            return 0;
        }
        char buf[16];
        int length=llama_token_to_piece(vocab,next,buf,sizeof(buf),0,false);
        if (length<1 || length>4) return 8;
        output.append(buf,length);
        tokens[0]=next;
        n=1;
    }
    return 9;
}
