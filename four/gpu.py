"""Run only inside an active GPU lease. Compare square compute and thin inference GEMMs."""
import argparse
import json
import statistics
import torch
import cuda.tile as ct
import tilelang
import tilelang.language as T


@ct.kernel
def multiply(a, b, c, k: ct.Constant[int]):
    i, j = ct.bid(0), ct.bid(1)
    acc = ct.full((64, 64), 0, dtype=ct.float32)
    for t in range(k // 32):
        x = ct.load(a, index=(i, t), shape=(64, 32))
        y = ct.load(b, index=(t, j), shape=(32, 64))
        acc = ct.mma(x, y, acc)
    ct.store(c, index=(i, j), tile=ct.astype(acc, ct.float16))


def make_tilelang(m, n, k):
    @T.prim_func
    def gemm(A: T.Tensor((m, k), "float16"), B: T.Tensor((k, n), "float16"),
             C: T.Tensor((m, n), "float16")):
        with T.Kernel(n // 64, m // 64, threads=128) as (bx, by):
            x = T.alloc_shared((64, 32), "float16")
            y = T.alloc_shared((32, 64), "float16")
            acc = T.alloc_fragment((64, 64), "float32")
            T.clear(acc)
            for t in T.Pipelined(k // 32, num_stages=3):
                T.copy(A[by * 64, t * 32], x)
                T.copy(B[t * 32, bx * 64], y)
                T.gemm(x, y, acc)
            T.copy(acc, C[by * 64, bx * 64])
    return tilelang.compile(gemm)


def compare(m, n, k):
    torch.manual_seed(41)
    # Exact small integers avoid ambiguity from accumulation order or FP16 rounding.
    def inputs(shape):
        return torch.randint(-1, 2, shape, device="cuda", dtype=torch.float16)
    a, b = inputs((m, k)), inputs((k, n))
    reference = (a.float() @ b.float()).half()
    stream = torch.cuda.current_stream()
    tl = make_tilelang(m, n, k)
    c = torch.empty_like(reference)
    variants = {
        "torch": lambda: torch.mm(a, b, out=c),
        "cuTile": lambda: ct.launch(stream, (m//64, n//64, 1), multiply, (a, b, c, k)),
        "TileLang": lambda: tl(a, b, c),
    }
    for name, run in variants.items():
        c.fill_(float("nan"))
        run()
        torch.testing.assert_close(c, reference, rtol=0, atol=0)
        for _ in range(10):
            run()
    torch.cuda.synchronize()
    times = {name: [] for name in variants}
    names = list(variants)
    for i in range(9):
        for name in names:
            start, end = torch.cuda.Event(enable_timing=True), torch.cuda.Event(enable_timing=True)
            start.record()
            for _ in range(50):
                variants[name]()
            end.record()
            end.synchronize()
            times[name].append(start.elapsed_time(end)*1000/50)
        names = names[1:] + names[:1]
    return dict(mnk=[m,n,k], us=times, median_us={k:statistics.median(v) for k,v in times.items()})


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--leased", required=True, action="store_true")
    parser.parse_args()
    torch.set_num_threads(4)
    for shape in [(2048,2048,2048), (64,12288,4096)]:
        print(json.dumps(compare(*shape)), flush=True)
