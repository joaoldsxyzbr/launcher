import importlib.util
from pathlib import Path
import unittest
from unittest.mock import Mock, call

spec = importlib.util.spec_from_file_location(
    "medir_fluidez", Path(__file__).with_name("medir-fluidez.py"))
module = importlib.util.module_from_spec(spec)
spec.loader.exec_module(module)


class MedirFluidezTest(unittest.TestCase):
    def test_startup_uses_total_time_not_wait_time(self):
        output = "Status: ok\r\nLaunchState: COLD\r\nTotalTime: 218\r\nWaitTime: 230\r\n"
        self.assertEqual(module.startup_time(output), 218)

    def test_rejects_unreliable_startup(self):
        for output in (
            "Status: ok\nLaunchState: HOT\nTotalTime: 7",
            "Status: timeout\nTotalTime: 5000",
            "Status: ok\nTotalTime: -1",
            "Status: ok\nWaitTime: 4",
            "Status: ok\nTotalTime: 0",
        ):
            with self.subTest(output=output), self.assertRaises(module.MeasurementError):
                module.startup_time(output)

    def test_collects_only_numeric_metrics_and_ignores_legacy(self):
        output = """** Graphics info for pid 43 [br.com.joaolds.launcher] **
Total frames rendered: 200
Janky frames: 19 (9.5%)
Janky frames (legacy): 100 (50.00%)
50th percentile: 10ms
95th percentile: 24ms
99th percentile: 50ms
50th gpu percentile: 3ms
com.outro.app/.OutraTela
"""
        self.assertEqual(module.scroll_stats(output), {
            "frames": 200, "janky_frames": 19, "janky_percent": 9.5, "p50_ms": 10,
            "p95_ms": 24, "p99_ms": 50,
        })

    def test_rejects_empty_and_ambiguous_frame_results(self):
        stats = ("Janky frames: 0 (0.00%)\n50th percentile: 5ms\n"
                 "95th percentile: 10ms\n99th percentile: 14ms\n")
        for output in (
            "Total frames rendered: 0\n" + stats,
            "Total frames rendered: 220\n" + stats + "Total frames rendered: 220\n" + stats,
            "No process found",
        ):
            with self.subTest(output=output), self.assertRaises(module.MeasurementError):
                module.scroll_stats(output)

    def test_startup_aborts_before_force_stop_when_home_is_current_or_unknown(self):
        for state in ("launcher-home", "unknown-home", ""):
            with self.subTest(state=state):
                adb = Mock(return_value=state)
                with self.assertRaises(module.MeasurementError):
                    module.measure_startup(adb, 5)
                self.assertEqual(adb.call_count, 1)
                self.assertNotIn("am start", str(adb.call_args))

    def test_scroll_resets_before_swipes_and_reads_after(self):
        trace = []
        valid = ("Total frames rendered: 100\nJanky frames: 4 (4.00%)\n"
                 "50th percentile: 5ms\n95th percentile: 10ms\n99th percentile: 14ms\n")

        def adb(*args):
            trace.append(args)
            return valid if args[-1] == module.PACKAGE else ""

        def ready(_prompt):
            trace.append("ready")

        def elapsed(seconds):
            trace.append(seconds)

        result = module.measure_scroll(adb, ready, elapsed)
        self.assertEqual(trace, [
            "ready", ("dumpsys", "gfxinfo", module.PACKAGE, "reset"), 15,
            ("dumpsys", "gfxinfo", module.PACKAGE),
        ])
        self.assertEqual(result["frames"], 100)

    def test_startup_records_cold_trials_and_median(self):
        adb = Mock(side_effect=[
            value for ms in (250, 100, 150)
            for value in ("different-home", f"Status: ok\nLaunchState: COLD\nTotalTime: {ms}")
        ])
        self.assertEqual(module.measure_startup(adb, 3, wait=lambda _: None), {
            "cold_ttid_ms": [250, 100, 150], "median_cold_ttid_ms": 150,
        })
        self.assertEqual(adb.call_args_list[1::2], [
            call("am", "start", "-S", "-W", "-a", "android.intent.action.MAIN",
                 "-c", "android.intent.category.LAUNCHER", "-n", module.COMPONENT),
        ] * 3)


if __name__ == "__main__":
    unittest.main()
