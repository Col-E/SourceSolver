package software.coley.sourcesolver.util.compat;

import com.sun.tools.javac.parser.Lexer;
import com.sun.tools.javac.parser.ScannerFactory;
import com.sun.tools.javac.parser.Tokens;
import com.sun.tools.javac.util.Context;
import jakarta.annotation.Nonnull;

/**
 * Pre-processing hacks to clean up input Java source that may have junk artifacts from decompilers.
 *
 * @author Matt Coley
 */
public class DecompilationFixes {
	/**
	 * @param context
	 * 		Parser context to use for scanning.
	 * @param source
	 * 		Source to clean up.
	 *
	 * @return Cleaned up source.
	 */
	@Nonnull
	public static String cleanup(@Nonnull Context context, @Nonnull String source) {
		return stripQualifiedDeclarationNames(context, source);
	}

	/**
	 * @param context
	 * 		Parser context to use for scanning.
	 * @param source
	 * 		Source to clean up.
	 *
	 * @return Source with qualified names in type declarations stripped to just the final name.
	 */
	@Nonnull
	private static String stripQualifiedDeclarationNames(@Nonnull Context context, @Nonnull String source) {
		// Use javac's scanner so comments, string literals, and class literals are never mistaken for declarations.
		Lexer lexer = ScannerFactory.instance(context).newScanner(source, false);
		char[] chars = null;
		while (lexer.token().kind != Tokens.TokenKind.EOF) {
			if (isTypeDeclarationKeyword(lexer.token())) {
				// Find the final segment of a 'Name(.Name)*' sequence which follows the keyword.
				int last = 1;
				if (lexer.token(last).kind == Tokens.TokenKind.IDENTIFIER) {
					while (lexer.token(last + 1).kind == Tokens.TokenKind.DOT && lexer.token(last + 2).kind == Tokens.TokenKind.IDENTIFIER)
						last += 2;
					if (last > 1) {
						if (chars == null)
							chars = source.toCharArray();
						blank(chars, lexer.token(1).pos, lexer.token(last).pos);
					}
				}
			}
			lexer.nextToken();
		}
		return chars == null ? source : new String(chars);
	}

	private static boolean isTypeDeclarationKeyword(@Nonnull Tokens.Token token) {
		return switch (token.kind) {
			case CLASS, INTERFACE, ENUM -> true;
			// 'record' is a restricted identifier, so javac lexes it as a plain identifier.
			case IDENTIFIER -> token.name().contentEquals("record");
			default -> false;
		};
	}

	private static void blank(@Nonnull char[] chars, int begin, int end) {
		for (int i = begin; i < end; i++)
			if (chars[i] != '\n' && chars[i] != '\r')
				chars[i] = ' ';
	}
}
