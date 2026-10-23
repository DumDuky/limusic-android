import { listen } from '@tauri-apps/api/event';
import { invoke } from '@tauri-apps/api/core';
import { page } from '$app/state';
import { android } from './mobile.svelte';
import { np, ui } from './player.svelte';
import { signin } from './signin.svelte';
import { lyricView } from './mobile.svelte';

/**
 * Android Back, routed through the SPA.
 *
 * The native side calls `window.__limusicBack()` directly (see MainActivity), because a Tauri event
 * round trip made Back feel unresponsive and let a sheet stay open for several presses. The return
 * value tells Kotlin whether the app handled it:
 *
 *   "handled" — a layer closed or history moved; stay in the app
 *   "exit"    — nothing left to close; background the activity
 *
 * Order matters: topmost modal, then the whole player surface (including cinematic lyrics), then
 * route history, then exit.
 */
export function initBack(): () => void {
	if (!android) return () => {};

	const handle = (): 'handled' | 'exit' => {
		if (ui.settingsOpen) {
			ui.settingsOpen = false;
			return 'handled';
		}
		if (ui.customizeOpen) {
			ui.customizeOpen = false;
			return 'handled';
		}
		if (signin.open) {
			signin.open = false;
			return 'handled';
		}
		if (lyricView.full || np.open) {
			lyricView.full = false;
			np.open = false;
			return 'handled';
		}
		// Any other dialog (playlist editor, share, import, channel picker, ...). Bits UI closes on
		// Escape; the close button is the fallback for dialogs that ignore the key. `[role=dialog]`
		// catches the portaled dialogs even when their data-slot attribute is not the one queried.
		const dialog = document.querySelector(
			'[data-slot="dialog-content"], [role="dialog"]'
		) as HTMLElement | null;
		if (dialog) {
			document.dispatchEvent(
				new KeyboardEvent('keydown', { key: 'Escape', bubbles: true, cancelable: true })
			);
			(
				dialog.querySelector(
					'[data-slot="dialog-close"], button[data-slot="dialog-close"], [aria-label="Close"]'
				) as HTMLElement | null
			)?.click();
			return 'handled';
		}
		if (
			document.querySelector(
				'[data-slot="popover-content"], [data-slot="select-content"], [role="menu"], [data-slot="dropdown-menu-content"]'
			)
		) {
			document.dispatchEvent(
				new KeyboardEvent('keydown', { key: 'Escape', bubbles: true, cancelable: true })
			);
			return 'handled';
		}
		if (page.url.pathname !== '/') {
			history.back();
			return 'handled';
		}
		return 'exit';
	};

	// Exposed for MainActivity.evaluateJavascript. Kept only while the app is alive.
	(window as unknown as { __limusicBack?: () => string }).__limusicBack = handle;

	// Fallback for any native path still emitting the event instead of calling the function.
	const unlisten = listen('android-back', () => {
		if (handle() === 'exit') invoke('android_background').catch(() => {});
	});

	return () => {
		delete (window as unknown as { __limusicBack?: () => string }).__limusicBack;
		unlisten.then((u) => u()).catch(() => {});
	};
}
