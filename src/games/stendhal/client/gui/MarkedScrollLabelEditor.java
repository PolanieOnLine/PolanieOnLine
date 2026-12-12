/* Copyright (C) 2026 - PolanieOnLine; GPL version 2 or later. */
package games.stendhal.client.gui;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Dimension;
import java.awt.event.ActionEvent;
import java.util.function.Consumer;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.KeyStroke;

import games.stendhal.client.ClientLanguage;
import games.stendhal.common.MarkedScrollLabel;

/** Editable content of the small in-game scroll naming window. */
final class MarkedScrollLabelEditor extends JPanel {
	private static final long serialVersionUID = 1L;
	final JTextField labelField = new JTextField(22);
	final JButton save = new JButton(ClientLanguage.getText("Zapisz"));
	final JButton cancel = new JButton(ClientLanguage.getText("Anuluj"));
	private final JLabel error = new JLabel(" ");

	MarkedScrollLabelEditor(final String label, final Consumer<String> submit, final Runnable close) {
		super(new BorderLayout(0, 8));
		setOpaque(false);
		setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
		final JPanel fields = new JPanel();
		fields.setLayout(new BoxLayout(fields, BoxLayout.Y_AXIS));
		fields.setOpaque(false);
		final JLabel prompt = new JLabel(ClientLanguage.getText("Nazwa zwoju"));
		prompt.setLabelFor(labelField);
		fields.add(prompt);
		labelField.setText(label);
		UiTranslation.preserve(labelField);
		fields.add(labelField);
		fields.add(new JLabel(ClientLanguage.getText("Zmiana obejmuje cały stos.")));
		fields.add(new JLabel(ClientLanguage.getText("Puste pole przywraca zwykłą nazwę.")));
		error.setPreferredSize(new Dimension(310, 50));
		fields.add(error);
		add(fields, BorderLayout.CENTER);
		final JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
		buttons.setOpaque(false);
		buttons.add(save);
		buttons.add(cancel);
		add(buttons, BorderLayout.SOUTH);
		save.addActionListener(event -> {
			final String raw = labelField.getText();
			if (!MarkedScrollLabel.isValid(raw)) {
				error.setText("<html><body width='290'>" + ClientLanguage.getText(
						"Nazwa może mieć najwyżej 32 znaki i nie może zawierać znaczników ani znaków sterujących.") + "</body></html>");
				revalidate();
				return;
			}
			submit.accept(raw);
			close.run();
		});
		cancel.addActionListener(event -> close.run());
		labelField.addActionListener(event -> save.doClick());
		getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke("ESCAPE"), "cancel");
		getActionMap().put("cancel", new AbstractAction() {
			@Override public void actionPerformed(final ActionEvent event) {
				close.run();
			}
		});
	}
}
