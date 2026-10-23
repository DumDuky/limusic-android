// Sign-in sheet state. Shared by the Account menu, the Library banner and the dialog itself.
export const signin = $state({
	open: false,
	busy: false,
	error: null as string | null
});

export function openSignIn() {
	signin.open = true;
	signin.error = null;
}
