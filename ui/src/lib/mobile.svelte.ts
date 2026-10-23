// Phone/tablet layout state. One listener, initialized once by the root layout.
//
// Two separate questions:
//  - `android`: we are inside the Android app. Chrome that belongs to a desktop window (titlebar,
//    resize borders, mini player, updater banner) has no meaning there.
//  - `compact`: the usable width is phone-sized. A narrow desktop window gets the same compact
//    player and a hidden sidebar rail, without losing its titlebar.
import { browser } from '$app/environment';

const ua = browser ? navigator.userAgent : '';
export const android = browser && /Android/i.test(ua);

export const vp = $state({
	compact: false,
	android,
	width: 0,
	height: 0
});

/** The phone player's cinematic lyrics overlay. Shared with the Back handler. */
export const lyricView = $state({ full: false });

/** Everything that puts a dialog into phone mode: a phone, or a very narrow window. */
export const phone = () => vp.width < 640;

function sync() {
	if (!browser) return;
	vp.width = window.innerWidth;
	vp.height = window.innerHeight;
	// Width-based on Android too: a folded cover screen is a phone, an unfolded Fold or tablet gets
	// the sidebar/desktop player and the extra columns. `android` still controls the platform
	// chrome (safe areas, no titlebar), separately from the layout.
	vp.compact = vp.width <= 820;
	document.documentElement.classList.toggle('compact-app', vp.compact);
}

let started = false;

export function initMobile() {
	if (!browser || started) return;
	started = true;
	sync();
	document.documentElement.classList.toggle('android-app', vp.android);
	// Safe areas: Android reports the cutout/gesture insets through env(); the viewport has to opt
	// in with `viewport-fit=cover` (app.html) or they are all zero.
	window.addEventListener('resize', sync, { passive: true });
	window.addEventListener('orientationchange', sync, { passive: true });
}
